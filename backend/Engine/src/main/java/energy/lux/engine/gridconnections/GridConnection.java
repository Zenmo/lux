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
    // required methods (f_connectToJ_EA:320, f_removeTheJ_EA:436, f_isActive:867) are already present
    // with
    // matching signatures, so declaring it here is faithful and lets the loader do `new
    // EAProduction(gc,...)`.
    public EnergyModel energyModel;
    public ZLink connections = new ZLink();
    public double v_previousPowerElectricity_kW = 0;
    public double v_currentEnergyCurtailed_kW;
    public double v_currentPrimaryEnergyProductionHeatpumps_kW;
    // Heat balance of previous timestep
    public double v_previousPowerHeat_kW = 0;
    public boolean v_hasQuarterHourlyValues;
    public FlowsMap fm_currentConsumptionFlows_kW = new FlowsMap();
    public FlowsMap fm_currentProductionFlows_kW = new FlowsMap();
    public double v_currentPrimaryEnergyProduction_kW;
    public double v_currentFinalEnergyConsumption_kW;
    public FlowsMap fm_currentBalanceFlows_kW = new FlowsMap();
    public double v_batteryStoredEnergy_kWh;
    public RapidRunData v_rapidRunData;
    public LiveData v_liveData;
    public RapidRunData v_previousRunData = null;
    public AssetsMetaData v_liveAssetsMetaData = new AssetsMetaData(this);
    public ConnectionScenarioMetaData v_scenarioMetaData = new ConnectionScenarioMetaData(this);
    public ConnectionMetaData v_liveConnectionMetaData = new ConnectionMetaData(this);
    public ValueMap fm_currentAssetFlows_kW = new ValueMap(OL_AssetFlowCategories.class);
    public RapidRunData v_originalRapidRunData;
    public FlowsMap fm_consumptionForHeating_kW = new FlowsMap();
    public FlowsMap fm_heatFromEnergyCarrier_kW = new FlowsMap();
    public ChargePoint p_chargePoint;
    // Is variable to be able to make it private, but functions as a parameter -> doesnt change during
    // rapid run.
    public I_EnergyManagement p_energyManagement;
    public String p_parentNodeElectricID;
    public String p_gridConnectionID;
    public String p_parentNodeHeatID;
    public EABuilding p_BuildingThermalAsset;
    public String p_ownerID;
    public EAStorageElectric p_batteryAsset;
    public EAStorageHeat p_heatBuffer;
    public EAStorageGas p_gasBuffer;
    public ActivityTrackerCooking p_cookingTracker;
    public OL_GridConnectionInsulationLabel p_insulationLabel;
    public EAProfile p_DHWAsset;
    public double p_longitude;
    public double p_latitude;
    public double p_floorSurfaceArea_m2;
    public ConnectionOwner p_owner;
    public double p_roofSurfaceArea_m2;
    public String p_purposeBAG;
    public int p_buildYear;
    public String p_annotation;
    // A Java class that contains all the relevant information about the grid connection address. The
    // class
    // contains a method .getAddress() which returns a formatted String of the address.
    public Address p_address;
    public GridNode p_parentNodeHeat;
    public GridNode p_parentNodeElectric;
    public boolean v_isActive = true;
    // PHASE2B port-gap fix: the AnyLogic GridConnection parameter v_isActive defaults to true
    // (GridConnection/Variables.xml:1006). The extractor dropped the default -> false, which made
    // f_initializePause() pause EVERY GC that does not explicitly set v_isActive (companies +
    // houses),
    // silently removing them from c_gridConnections and the balance loop. Production/charger/battery/
    // electrolyser creators still override this with v_isActive = initially_active().
    public OL_GridConnectionEnergyLabel p_energyLabel;
    public EAConversionAirConditioner p_airco;
    public ArrayList<EA> c_energyAssets = new ArrayList<>();
    public ArrayList<EAStorage> c_storageAssets = new ArrayList<>();
    public ArrayList<EAConsumption> c_consumptionAssets = new ArrayList<>();
    public ArrayList<EAProduction> c_productionAssets = new ArrayList<>();
    public ArrayList<EAConversion> c_conversionAssets = new ArrayList<>();
    public ArrayList<I_Vehicle> c_vehicleAssets = new ArrayList<>();
    public ArrayList<EAFuelVehicle> c_petroleumFuelVehicles = new ArrayList<>();
    public ArrayList<ActivityTrackerTrips> c_tripTrackers = new ArrayList<>();
    public ArrayList<EAProfile> c_profileAssets = new ArrayList<>();
    public ArrayList<GISObject> c_connectedGISObjects = new ArrayList<>();
    public ArrayList<EAFuelVehicle> c_hydrogenVehicles = new ArrayList<>();
    public ArrayList<EnergyCoop> c_parentCoops = new ArrayList<>();
    public ArrayList<EAChargingSession> c_chargingSessions = new ArrayList<>();
    // A collection of assets that can deliver heat. This collection does not include the heat buffer
    // or
    // thermal building.
    public ArrayList<EAConversion> c_heatingAssets = new ArrayList<>();
    public ArrayList<EAElectricVehicle> c_electricVehicles = new ArrayList<>();
    public ArrayList<EAFlex> c_flexAssets = new ArrayList<>();
    public ArrayList<EAFixed> c_fixedAssets = new ArrayList<>();
    public ArrayList<EAFlexProfile> c_flexProfileAssets = new ArrayList<>();
    // ---- AdditionalClassCode ----
    public final String p_uid = UUID.randomUUID().toString();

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
        return v_rapidRunData;
    }

    public LiveData getLiveData() {
        return v_liveData;
    }

    public RapidRunData getPreviousRapidRunData() {
        return v_previousRunData;
    }

    // The name to show for this connection: its company name when it has one, otherwise its address.
    public String getDisplayName() {
        if (p_annotation != null && !p_annotation.isBlank()) {
            return p_annotation;
        }
        // A company that filled in the survey is known by its own name.
        if (p_owner != null && p_owner.p_detailedCompany && p_ownerID != null && !p_ownerID.isBlank()) {
            return p_ownerID;
        }
        String streetAddress = p_address != null ? p_address.getStreetAddress() : null;
        if (streetAddress != null) {
            return streetAddress;
        }
        // An asset without an address is known by the name of its own shape on the map.
        for (GISObject gisObject : c_connectedGISObjects) {
            boolean hasName = gisObject.p_annotation != null && !gisObject.p_annotation.isBlank();
            if (hasName && !(gisObject instanceof GISBuilding)) {
                return gisObject.p_annotation;
            }
        }
        return p_gridConnectionID;
    }

    public static void forceSetOwner(Agent agent, AgentArrayList pop) throws Exception {
        Agent owner = pop.getOwner();
        Field f = Agent.class.getDeclaredField("d");
        f.setAccessible(true);
        f.set(agent, owner);
        Field ff = Agent.class.getDeclaredField("j");
        ff.setAccessible(true);
        ff.set(agent, pop);
        /*Field c = Agent.class.getDeclaredField("c");
    traceln("Field c: %s", c);
    c.setAccessible(true);
    c.toString();*/
    }

    @Override
    public void onCreate() {
        super.onCreate();

        energyModel.c_gridConnections.add(this);

        v_liveData = new LiveData();
        v_liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.connectionMetaData = v_liveConnectionMetaData;
        v_liveData.assetsMetaData = v_liveAssetsMetaData;
    }

    // ---- Functions ----
    void f_connectToParents() {
        GridNode myParentNodeElectric =
                findFirst(energyModel.pop_gridNodes, p -> p.p_gridNodeID.equals(p_parentNodeElectricID));
        if (myParentNodeElectric != null) {
            p_parentNodeElectric = myParentNodeElectric;
            myParentNodeElectric.f_connectToChild(this);
        }

        if (p_parentNodeHeatID != null) {
            f_connectToHeatGridNode();
        }

        if (p_owner == null) {
            p_owner = findFirst(energyModel.pop_connectionOwners, p -> p.p_actorID.equals(p_ownerID));
        }

        if (p_owner != null) {
            p_owner.f_connectToChild(this);
        }
    }

    void f_connectionMetering(TimeVariables timeVariables, boolean isRapidRun) {
        if (DoubleCompare.greaterThanZero(abs(fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.HEAT)))
                && p_parentNodeHeat == null) {
            // if (p_BuildingThermalAsset == null || !p_BuildingThermalAsset.hasHeatBuffer()) {
            traceln("heat consumption: %s kW", fm_currentConsumptionFlows_kW.get(OL_EnergyCarriers.HEAT));
            traceln("heat production: %s kW", fm_currentProductionFlows_kW.get(OL_EnergyCarriers.HEAT));
            traceln("Heat unbalance in gridConnection: " + p_gridConnectionID);
            // }
        }

        if (isRapidRun) {
            f_rapidRunDataLogging(timeVariables);
        } else {
            f_fillLiveDataSets(timeVariables);
        }
    }

    void f_operateFlexAssets(TimeVariables timeVariables) {
        if (p_energyManagement != null) {
            p_energyManagement.manageFlexAssets(timeVariables);
        }
    }

    public void f_calculateEnergyBalance(TimeVariables timeVariables, boolean isRapidRun) {
        v_previousPowerElectricity_kW = fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY);
        v_previousPowerHeat_kW = fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.HEAT);

        fm_currentProductionFlows_kW.clear();
        fm_currentConsumptionFlows_kW.clear();
        fm_currentBalanceFlows_kW.clear();
        fm_currentAssetFlows_kW.clear();

        fm_heatFromEnergyCarrier_kW.clear();
        fm_consumptionForHeating_kW.clear();

        v_currentPrimaryEnergyProduction_kW = 0;
        v_currentFinalEnergyConsumption_kW = 0;

        v_currentEnergyCurtailed_kW = 0;
        v_currentPrimaryEnergyProductionHeatpumps_kW = 0;
        v_batteryStoredEnergy_kWh = 0;

        v_liveConnectionMetaData.updateGridCapacitySharingManager(timeVariables);

        c_vehicleAssets.forEach(vehicle -> getTripTracker(vehicle).manageActivities(vehicle, timeVariables, p_chargePoint));
        c_chargingSessions.forEach(cs -> cs.manageCurrentChargingSession(timeVariables, p_chargePoint, this));

        f_operateFixedAssets(timeVariables);
        f_operateFlexAssets(timeVariables);

        f_connectionMetering(timeVariables, isRapidRun);
    }

    void f_operateFixedAssets(TimeVariables timeVariables) {
        for (EAFixed j_ea : c_fixedAssets) {
            FlowPacket flowPacket = j_ea.f_updateAllFlows(timeVariables);
            f_addFlows(flowPacket, j_ea);
        }
    }

    public void f_resetStates(TimeVariables timeVariables) {
        fm_currentProductionFlows_kW.clear();
        fm_currentConsumptionFlows_kW.clear();
        fm_currentBalanceFlows_kW.clear();
        fm_heatFromEnergyCarrier_kW.clear();
        fm_consumptionForHeating_kW.clear();
        // fm_currentAssetFlows_kW.clear(); // Why not this one?? (I'd have to check, but all these fm's
        // are reset at calculateEnergyBalance, so they possibly could all be removed, ~Luc 20/03/26)
        v_previousPowerElectricity_kW = 0;
        v_previousPowerHeat_kW = 0;

        v_rapidRunData.resetAccumulators(
                v_liveData.activeEnergyCarriers,
                v_liveData.activeConsumptionEnergyCarriers,
                // f_initializeAccumulators();
                v_liveData.activeProductionEnergyCarriers
        );
        // Reset specific variables/collections in specific GC types (GCProduction, GConversion, etc.)
        f_resetSpecificGCStates();
        // Reset other classes
        if (p_energyManagement != null) {
            p_energyManagement.storeStatesAndReset();
        }

        if (p_chargePoint != null) {
            p_chargePoint.storeStatesAndReset();
        }

        c_energyAssets.forEach(ea -> ea.storeStatesAndReset());

        c_vehicleAssets.forEach(vehicle -> {
            ActivityTrackerTrips tripTracker = getTripTracker(vehicle);
            tripTracker.storeStatesAndReset();
            tripTracker.setStartIndex(vehicle, timeVariables, f_getChargePoint());
        });

        if (p_cookingTracker != null) {
            p_cookingTracker.storeStatesAndReset();
        }
    }

    void f_setOperatingSwitches() {
        if (this instanceof GCDistrictHeating gc) {
            // Temporarily disabled while transfering to class-based energy assets!
            gc.f_setConfigurationBooleans();
        }
    }

    public void f_connectToJ_EA(EA j_ea, TimeParameters timeParameters) {
        f_addEnergyCarriersAndAssetCategoriesFromEA(j_ea, timeParameters, energyModel.p_timeVariables);

        energyModel.c_energyAssets.add(j_ea);
        c_energyAssets.add(j_ea);
        // If EMS is present: set checked boolean to false. Also for fixed assets: (heating management
        // looks at those as well).
        if (p_energyManagement != null) {
            p_energyManagement.setChecked(false);
        }

        if (j_ea instanceof EAFixed j_eaFixed) {
            f_connectToJ_EAFixed(j_eaFixed, timeParameters);
        } else if (j_ea instanceof EAFlex j_eaFlex) {
            f_connectToJ_EAFlex(j_eaFlex, timeParameters);
        } else {
            throw new RuntimeException("Trying to connect an EA to a GC that is neither EAFixed or EAFlex!");
        }
    }

    public void f_initialize(TimeParameters timeParameters, TimeVariables timeVariables) {
        if (v_liveConnectionMetaData.getPhysicalCapacity_kW() < 0) {
            throw new RuntimeException(
                    "Exception: GridConnection " + p_gridConnectionID + " has negative physical connection capacity!"
            );
        } else if (v_liveConnectionMetaData.getContractedDeliveryCapacity_kW() < 0) {
            throw new RuntimeException(
                    "Exception: GridConnection " + p_gridConnectionID + " has negative contracted delivery capacity!"
            );
        } else if (v_liveConnectionMetaData.getContractedFeedinCapacity_kW() < 0) {
            throw new RuntimeException(
                    "Exception: GridConnection " + p_gridConnectionID + " has negative contracted feed in capacity!"
            );
        }
        if (v_isActive && v_liveConnectionMetaData.getPhysicalCapacity_kW() == 0) {
            traceln("Warning: GridConnection %s has a physical connection capacity of 0 kW.", p_gridConnectionID);
        }

        if (c_connectedGISObjects.size() > 0) {
            if (p_longitude == 0) {
                p_longitude = c_connectedGISObjects.get(0).p_longitude;
            }
            // Get longitude of first building (only used to get nearest trafo)
            ;
            if (p_latitude == 0) {
                p_latitude = c_connectedGISObjects.get(0).p_latitude;
            }
            // Get latitude of first building (only used to get nearest trafo)
            ;
            setLatLon(p_latitude, p_longitude);
            // If GC has no assigned trafo_id --> Assign to nearest trafo
            if (p_parentNodeElectricID == null) {
                // Set nearest agent as trafo (electricity nodes only: heat nodes with a parent are non-root too)
                GridNode nearestLVStation = getNearestAgent(findAll(energyModel.f_getNonRootGridNodes(),
                        GN -> GN.p_energyCarrier == OL_EnergyCarriers.ELECTRICITY));
                if (nearestLVStation != null) {
                    p_parentNodeElectricID = nearestLVStation.p_gridNodeID;
                }
            }
        }

        if (p_parentNodeElectricID == null) {
            p_parentNodeElectricID = findFirst(energyModel.pop_gridNodes, GN -> GN.p_energyCarrier.equals(
                    OL_EnergyCarriers.ELECTRICITY
            )).p_gridNodeID;
            traceln(
                    "GridConnection %s wasn't assigned a GridNodeElectric! Using first gridNode Electric in pop_gridNodes",
                    this
            );
        }

        f_connectToParents();
        if (p_parentNodeElectric == null) {
            traceln("GC: %s with id %s", this, p_gridConnectionID);
            traceln("GN id %s", p_parentNodeElectricID);
            throw new RuntimeException("Exception: GridConnection not connected to GridNodeElectric!");
        }

        f_setOperatingSwitches();
        // Initializing Live Data Class
        v_liveAssetsMetaData.updateActiveAssetData(new ArrayList<>(List.of(this)));
        v_liveData.createNewLiveDataSets(timeParameters, timeVariables);
    }

    public void f_addFlows(FlowPacket flowPacket, EA caller) {
        if (caller instanceof EAStorageElectric) {
            fm_currentBalanceFlows_kW.addFlow(
                    OL_EnergyCarriers.ELECTRICITY,
                    flowPacket.flowsMap.get(OL_EnergyCarriers.ELECTRICITY)
            );
            // Only allocate battery losses as consumption. Charging/discharging is neither production nor
            // consumption. Do we need an element in flowsmap indicating power into storage??
            fm_currentConsumptionFlows_kW.addFlow(OL_EnergyCarriers.ELECTRICITY, max(0, flowPacket.energyUse_kW));
            v_currentFinalEnergyConsumption_kW += max(0, flowPacket.energyUse_kW);
            v_batteryStoredEnergy_kWh += ((EAStorageElectric) caller).getCurrentStateOfCharge_kWh();
        } else {
            fm_currentBalanceFlows_kW.addFlows(flowPacket.flowsMap);
            for (OL_EnergyCarriers EC : flowPacket.flowsMap.keySet()) {
                double flow_kW = flowPacket.flowsMap.get(EC);
                if (flow_kW < 0) {
                    fm_currentProductionFlows_kW.addFlow(EC, -flow_kW);
                } else {
                    fm_currentConsumptionFlows_kW.addFlow(EC, flow_kW);
                }
            }
            v_currentPrimaryEnergyProduction_kW += max(0, -flowPacket.energyUse_kW);
            v_currentFinalEnergyConsumption_kW += max(0, flowPacket.energyUse_kW);
        }

        if (caller instanceof I_HeatingAsset heatingAsset) {
            fm_heatFromEnergyCarrier_kW.addFlows(heatingAsset.get_heatFromEnergyCarrier_kW());
            fm_consumptionForHeating_kW.addFlows(heatingAsset.get_consumptionForHeating_kW());
        }

        if (caller instanceof EAConversionHeatPump) {
            v_currentPrimaryEnergyProductionHeatpumps_kW -= flowPacket.energyUse_kW;
        }

        fm_currentAssetFlows_kW.addFlows(flowPacket.assetFlowsMap);
    }

    public void f_removeTheJ_EA(EA j_ea) {
        c_energyAssets.remove(j_ea);
        energyModel.c_energyAssets.remove(j_ea);
        // If EMS is present: set checked boolean to false. Also for fixed assets: (heating management
        // looks at those as well).
        if (p_energyManagement != null) {
            p_energyManagement.setChecked(false);
        }

        if (j_ea instanceof EAFixed j_eaFixed) {
            f_removeTheJ_EAFixed(j_eaFixed);
        } else if (j_ea instanceof EAFlex j_eaFlex) {
            f_removeTheJ_EAFlex(j_eaFlex);
        } else {
            throw new RuntimeException("Trying to remove an EA from a GC that is neither EAFixed or EAFlex!");
        }
    }

    void f_resetSpecificGCStates() {
        // to be overwritten by child GCs!
    }

    public void f_resetStatesAfterRapidRun() {
        // Reset specificGC states after rapid run
        f_resetSpecificGCStatesAfterRapidRun();
        // Restore other classes
        if (p_energyManagement != null) {
            p_energyManagement.restoreStates();
        }

        if (p_chargePoint != null) {
            p_chargePoint.restoreStates();
        }

        c_energyAssets.forEach(ea -> ea.restoreStates());

        c_tripTrackers.forEach(tt -> tt.restoreStates());

        if (p_cookingTracker != null) {
            p_cookingTracker.restoreStates();
        }
    }

    void f_resetSpecificGCStatesAfterRapidRun() {
        // to be overwritten by child GCs!
    }

    public void f_removeFlows(FlowPacket flowPacket, EA caller) {
        for (OL_EnergyCarriers EC : flowPacket.flowsMap.keySet()) {
            fm_currentBalanceFlows_kW.addFlow(EC, -flowPacket.flowsMap.get(EC));

            if (flowPacket.flowsMap.get(EC) < 0) {
                fm_currentProductionFlows_kW.addFlow(EC, flowPacket.flowsMap.get(EC));
            } else if (flowPacket.flowsMap.get(EC) > 0) {
                fm_currentConsumptionFlows_kW.addFlow(EC, -flowPacket.flowsMap.get(EC));
            }
        }

        if (caller instanceof EAStorageElectric) {
            // Only allocate battery losses as consumption. Charging/discharging is neither production nor
            // consumption. Do we need an element in flowsmap indicating power into storage??
            fm_currentConsumptionFlows_kW.addFlow(OL_EnergyCarriers.ELECTRICITY, max(0, flowPacket.energyUse_kW));
            v_currentFinalEnergyConsumption_kW += max(0, flowPacket.energyUse_kW);
        } else {
            double curtailment_kW = max(0, -flowPacket.energyUse_kW);
            double lostLoad_kW = max(0, flowPacket.energyUse_kW);
            v_currentEnergyCurtailed_kW += curtailment_kW;
            v_currentPrimaryEnergyProduction_kW -= curtailment_kW;
            v_currentFinalEnergyConsumption_kW -= lostLoad_kW;
        }

        if (caller instanceof EAConversionHeatPump) {
            v_currentPrimaryEnergyProductionHeatpumps_kW += flowPacket.energyUse_kW;
        }
        fm_currentAssetFlows_kW.removeFlows(flowPacket.assetFlowsMap);
        /*for(var AC : flowPacket.assetFlowsMap.keySet()) {
    	fm_currentAssetFlows_kW.addFlow(AC, -flowPacket.assetFlowsMap.get(AC));
    }*/
    }

    void f_fillLiveDataSets(TimeVariables timeVariables) {
        v_liveData.addTimeStep(
                timeVariables.getAnyLogicTime_h(),
                fm_currentBalanceFlows_kW,
                fm_currentConsumptionFlows_kW,
                fm_currentProductionFlows_kW,
                fm_currentAssetFlows_kW,
                v_currentPrimaryEnergyProduction_kW,
                v_currentFinalEnergyConsumption_kW,
                v_currentPrimaryEnergyProductionHeatpumps_kW,
                v_currentEnergyCurtailed_kW,
                v_batteryStoredEnergy_kWh,
                getCurrentInstalledBatteryCapacity_kWh()
        );
    }

    void f_rapidRunDataLogging(TimeVariables timeVariables) {
        v_rapidRunData.addTimeStep(
                fm_currentBalanceFlows_kW,
                fm_currentConsumptionFlows_kW,
                fm_currentProductionFlows_kW,
                fm_heatFromEnergyCarrier_kW,
                fm_consumptionForHeating_kW,
                fm_currentAssetFlows_kW,
                v_currentPrimaryEnergyProduction_kW,
                v_currentFinalEnergyConsumption_kW,
                v_currentPrimaryEnergyProductionHeatpumps_kW,
                v_currentEnergyCurtailed_kW,
                v_batteryStoredEnergy_kWh / 1000,
                timeVariables
        );
    }

    public void f_setActive(boolean setActive, TimeParameters timeParameters, TimeVariables timeVariables) {
        if ((energyModel.c_pausedGridConnections.contains(this) && !setActive)
                || (!energyModel.c_pausedGridConnections.contains(this) && setActive)) {
            return;
        }

        if (!setActive) {
            energyModel.c_gridConnections.remove(this);
            energyModel.c_pausedGridConnections.add(this);
            // Set GIS Region visibility
            for (GISObject obj : c_connectedGISObjects) {
                // gisRegion is the AnyLogic client-side drawing object; headless never creates one
                // (GIS geometry is served to the frontend from p_GISRegion_coords instead), so
                // visibility is a no-op here rather than an NPE.
                if (obj.gisRegion != null) {
                    obj.gisRegion.setVisible(false);
                }
            }

            for (EnergyCoop coop : c_parentCoops) {
                double coopContractDeliveryCapacity_kW =
                        coop.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                double coopContractFeedinCapacity_kW = coop.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
                coopContractDeliveryCapacity_kW -= v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                coopContractFeedinCapacity_kW -= v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
                double coopPhysicalCapacity_kW = max(coopContractDeliveryCapacity_kW, coopContractFeedinCapacity_kW);
                coop.v_liveConnectionMetaData.setCapacities_kW(
                        coopContractDeliveryCapacity_kW,
                        coopContractFeedinCapacity_kW,
                        coopPhysicalCapacity_kW
                );
            }
            // Is setting all of these to zero overkill?
            fm_currentProductionFlows_kW.clear();
            fm_currentConsumptionFlows_kW.clear();
            fm_currentBalanceFlows_kW.clear();
            fm_currentAssetFlows_kW.clear();
            fm_heatFromEnergyCarrier_kW.clear();
            fm_consumptionForHeating_kW.clear();

            v_previousPowerElectricity_kW = 0;
            v_previousPowerHeat_kW = 0;

            v_currentEnergyCurtailed_kW = 0;
            v_currentPrimaryEnergyProductionHeatpumps_kW = 0;
            v_batteryStoredEnergy_kWh = 0;

            v_isActive = setActive;
        } else {
            // traceln("Activating gridConnection");
            energyModel.c_gridConnections.add(this);
            energyModel.c_pausedGridConnections.remove(this);
            // Set GIS Region visibility
            for (GISObject obj : c_connectedGISObjects) {
                // gisRegion is the AnyLogic client-side drawing object; headless never creates one
                // (GIS geometry is served to the frontend from p_GISRegion_coords instead), so
                // visibility is a no-op here rather than an NPE.
                if (obj.gisRegion != null) {
                    obj.gisRegion.setVisible(true);
                }
            }
            // v_isActive must be true before calling updateActiveAssetData!
            v_isActive = setActive;
            v_liveAssetsMetaData.updateActiveAssetData(new ArrayList<>(List.of(this)));
            v_liveAssetsMetaData.activeAssetFlows.forEach(AFC -> energyModel
                .getLiveData()
                .addAssetFlowCategory(AFC, energyModel.b_isInitialized, timeParameters, timeVariables));
            v_liveAssetsMetaData.activeAssetFlows.forEach(AFC -> c_parentCoops.forEach(coop -> coop
                .getLiveData()
                .addAssetFlowCategory(AFC, energyModel.b_isInitialized, timeParameters, timeVariables)));

            for (EnergyCoop coop : c_parentCoops) {
                double coopContractDeliveryCapacity_kW =
                        coop.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                double coopContractFeedinCapacity_kW = coop.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
                coopContractDeliveryCapacity_kW += v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                coopContractFeedinCapacity_kW += v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
                double coopPhysicalCapacity_kW = max(coopContractDeliveryCapacity_kW, coopContractFeedinCapacity_kW);
                coop.v_liveConnectionMetaData.setCapacities_kW(
                        coopContractDeliveryCapacity_kW,
                        coopContractFeedinCapacity_kW,
                        coopPhysicalCapacity_kW
                );

                if (!v_liveConnectionMetaData.getContractedDeliveryCapacityKnown()) {
                    coop.v_liveConnectionMetaData.setContractedDeliveryCapacityKnown(false);
                }
                if (!v_liveConnectionMetaData.getContractedFeedinCapacityKnown()) {
                    coop.v_liveConnectionMetaData.setContractedFeedinCapacityKnown(false);
                }
            }
            // Fast forward time dependent energy assets (if present)
            c_chargingSessions.forEach(cs -> cs.fastForwardCharingSessions(timeVariables.getT_h(), p_chargePoint));
            c_vehicleAssets.forEach(vehicle -> vehicle.setAvailability(true));
            restartTripTrackers(timeVariables);
            // Initialize datasets for all EC and AssetFlowCategories and clear all.
            v_liveData.createNewLiveDataSets(timeParameters, timeVariables);
        }
    }

    public void restartTripTrackers(TimeVariables timeVariables) {
        c_vehicleAssets.forEach(vehicle -> getTripTracker(vehicle).restartAt(vehicle, timeVariables, p_chargePoint));
    }

    // Every vehicle connected here has one: f_connectTripTracker gives a vehicle without a tracker a new one.
    private ActivityTrackerTrips getTripTracker(I_Vehicle vehicle) {
        ActivityTrackerTrips tripTracker = vehicle.getTripTracker();
        if (tripTracker == null) {
            throw new IllegalStateException(String.format(
                    "Vehicle %s of grid connection %s has no trip tracker",
                    vehicle,
                    p_gridConnectionID
            ));
        }
        return tripTracker;
    }

    public void f_startAfterDeserialisation(TimeParameters timeParameters, TimeVariables timeVariables) {
        fm_currentProductionFlows_kW = new FlowsMap();
        fm_currentConsumptionFlows_kW = new FlowsMap();
        fm_currentBalanceFlows_kW = new FlowsMap();
        fm_currentAssetFlows_kW = new ValueMap(OL_AssetFlowCategories.class);
        fm_heatFromEnergyCarrier_kW = new FlowsMap();
        fm_consumptionForHeating_kW = new FlowsMap();

        v_liveData = new LiveData();
        v_liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);

        v_liveData.connectionMetaData = v_liveConnectionMetaData;
        v_liveData.assetsMetaData = v_liveAssetsMetaData;

        v_liveData.dsm_liveDemand_kW.createEmptyDataSets(
                v_liveData.activeConsumptionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveSupply_kW.createEmptyDataSets(
                v_liveData.activeProductionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveAssetFlows_kW.createEmptyDataSets(
                v_liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );

        for (EA j_ea : c_energyAssets) {
            f_addEnergyCarriersAndAssetCategoriesFromEA(j_ea, timeParameters, timeVariables);
        }
    }

    public void f_connectToHeatGridNode() {
        if (p_parentNodeHeatID == null) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + p_gridConnectionID
                            + " to a heat grid node: p_parentNodeHeatID is null."
            );
        }
        f_connectToHeatGridNode(resolveHeatGridNode(p_parentNodeHeatID));
    }

    public void f_connectToHeatGridNode(String heatNodeID) {
        if (heatNodeID == null) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + p_gridConnectionID + " to a null heatNodeID."
            );
        }
        f_connectToHeatGridNode(resolveHeatGridNode(heatNodeID));
    }

    private GridNode resolveHeatGridNode(String heatNodeID) {
        GridNode heatNode = findFirst(
                energyModel.pop_gridNodes,
                p -> heatNodeID.equals(p.p_gridNodeID) && p.p_energyCarrier == OL_EnergyCarriers.HEAT
        );
        if (heatNode == null) {
            GridNode nonHeatNode = findFirst(
                    energyModel.pop_gridNodes,
                    p -> heatNodeID.equals(p.p_gridNodeID)
            );
            if (nonHeatNode != null) {
                throw new RuntimeException(
                        "Cannot connect GridConnection " + p_gridConnectionID
                                + " to non-HEAT GridNode: " + heatNodeID
                );
            }
            throw new RuntimeException(
                    "GridConnection " + p_gridConnectionID
                            + " references unknown heat grid node: " + heatNodeID
            );
        }
        return heatNode;
    }

    public void f_connectToHeatGridNode(GridNode heatNode) {
        if (heatNode == null) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + p_gridConnectionID + " to a null heat GridNode."
            );
        }
        if (heatNode.p_energyCarrier != OL_EnergyCarriers.HEAT) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + p_gridConnectionID
                            + " to non-HEAT GridNode: " + heatNode.p_gridNodeID
            );
        }
        if (p_parentNodeHeat != null && p_parentNodeHeat != heatNode) {
            f_disconnectFromHeatGridNode();
        }
        p_parentNodeHeatID = heatNode.p_gridNodeID;
        p_parentNodeHeat = heatNode;
        if (!heatNode.c_connectedGridConnections.contains(this)) {
            heatNode.f_connectToChild(this);
        }
    }

    public void f_disconnectFromHeatGridNode() {
        if (p_parentNodeHeat != null) {
            p_parentNodeHeat.c_connectedGridConnections.remove(this);
            p_parentNodeHeat = null;
        }
        p_parentNodeHeatID = null;
    }

    public void f_removeAllHeatingAssets() {
        while (c_heatingAssets.size() > 0) {
            c_heatingAssets.get(0).removeEnergyAsset();
        }
    }

    public OL_GridConnectionHeatingType f_getCurrentHeatingType() {
        if (p_energyManagement != null) {
            return p_energyManagement.getCurrentHeatingType();
        } else {
            return OL_GridConnectionHeatingType.NONE;
        }
    }

    /** Keeps the heating preferences of the current heating management. */
    public void f_addHeatManagement(OL_GridConnectionHeatingType heatingType, boolean isGhost) {
        f_addHeatManagement(heatingType, isGhost, getHeatingPreferences());
    }

    public void f_addHeatManagement(
            OL_GridConnectionHeatingType heatingType,
            boolean isGhost,
            HeatingPreferences heatingPreferences
    ) {
        if (heatingType == OL_GridConnectionHeatingType.NONE) {
            return;
        }
        if (isGhost) {
            f_setExternalAssetManagement(new HeatingManagementGhost(this, energyModel.p_timeParameters, heatingType));
            return;
        }
        if (heatingType == OL_GridConnectionHeatingType.CUSTOM) {
            throw new RuntimeException("f_addHeatManagementToGC called with heating type CUSTOM");
        }

        boolean hasThermalBuilding = this.p_BuildingThermalAsset != null;
        boolean hasHeatBuffer = this.p_heatBuffer != null;
        Triple<OL_GridConnectionHeatingType, Boolean, Boolean> triple =
                Triple.of(heatingType, hasThermalBuilding, hasHeatBuffer);
        Class<? extends I_HeatingManagement> managementClass = energyModel.c_defaultHeatingStrategies.get(triple);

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
                .newInstance(this, energyModel.p_timeParameters, heatingType);
        } catch (Exception e) {
            e.printStackTrace();
        }

        heatingManagement.setHeatingPreferences(heatingPreferences);
        f_setExternalAssetManagement(heatingManagement);
    }

    public void f_activateV2GChargingMode(
            boolean enableV2G,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        p_energyManagement.setV2GActive(enableV2G);
        if (enableV2G) {
            v_liveData.addAssetFlowCategory(
                    OL_AssetFlowCategories.V2GPower_kW,
                    energyModel.b_isInitialized,
                    timeParameters,
                    timeVariables
            );
            energyModel
                .getLiveData()
                .addAssetFlowCategory(
                        OL_AssetFlowCategories.V2GPower_kW,
                        energyModel.b_isInitialized,
                        timeParameters,
                        timeVariables
                );
            c_parentCoops.forEach(coop -> coop
                .getLiveData()
                .addAssetFlowCategory(
                        OL_AssetFlowCategories.V2GPower_kW,
                        energyModel.b_isInitialized,
                        timeParameters,
                        timeVariables
                ));
        }
    }

    public void f_addChargingManagement(OL_ChargingAttitude chargingType) {
        if (chargingType == null) {
            if (c_electricVehicles.size() > 0) {
                throw new RuntimeException("Charging strategy needed when electric vehicles are present!");
            }
        }

        if (chargingType == OL_ChargingAttitude.CUSTOM) {
            throw new RuntimeException("f_addChargingManagementToGC called with charging type CUSTOM");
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
                .newInstance(this, energyModel.p_timeParameters);
        } catch (Exception e) {
            e.printStackTrace();
        }

        f_setExternalAssetManagement(chargingManagement);

        if (p_chargePoint == null) {
            p_chargePoint = new ChargePoint(true, true);
        }
    }

    void f_addEnergyCarriersAndAssetCategoriesFromEA(
            EA j_ea,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        v_liveData.addEnergyCarriersAndAssetFlowCategoriesFromEA(
                j_ea,
                energyModel.b_isInitialized,
                timeParameters,
                timeVariables
        );
        // Add energy carrier/afc also to coops/aggregators & energymodel
        energyModel
            .getLiveData()
            .addEnergyCarriersAndAssetFlowCategoriesFromEA(
                    j_ea,
                    energyModel.b_isInitialized,
                    timeParameters,
                    timeVariables
            );
        c_parentCoops.forEach(coop -> coop
            .getLiveData()
            .addEnergyCarriersAndAssetFlowCategoriesFromEA(
                    j_ea,
                    energyModel.b_isInitialized,
                    timeParameters,
                    timeVariables
            ));
    }

    public void f_setChargingManagement(I_ChargingManagement chargingManagement) {
        f_setExternalAssetManagement(chargingManagement);

        if (p_chargePoint == null) {
            p_chargePoint = new ChargePoint(true, true);
        }
    }

    public boolean f_getHeatingTypeIsGhost() {
        return f_getHeatingManagement() instanceof HeatingManagementGhost;
    }

    public void f_setHeatingPreferences(HeatingPreferences heatingPreferences) {
        f_getHeatingManagement().setHeatingPreferences(heatingPreferences);
    }

    public HeatingPreferences getHeatingPreferences() {
        if (f_getHeatingManagement() != null) {
            return f_getHeatingManagement().getHeatingPreferences();
        }
        return null;
    }

    public OL_ChargingAttitude f_getCurrentChargingType() {
        if (p_energyManagement != null) {
            return p_energyManagement.getCurrentChargingType();
        } else {
            return OL_ChargingAttitude.NONE;
        }
    }

    public boolean f_getV2GActive() {
        if (p_energyManagement != null) {
            return this.p_energyManagement.getV2GActive();
        } else {
            return false;
        }
    }

    public I_BatteryManagement f_getBatteryManagement() {
        return f_getExternalAssetManagement(I_BatteryManagement.class);
    }

    public void f_setHeatingManagement(I_HeatingManagement heatingManagement) {
        f_setExternalAssetManagement(heatingManagement);
    }

    public void f_setBatteryManagement(I_BatteryManagement batteryManagement) {
        f_setExternalAssetManagement(batteryManagement);
    }

    public I_ChargingManagement f_getChargingManagement() {
        return f_getExternalAssetManagement(I_ChargingManagement.class);
    }

    public I_HeatingManagement f_getHeatingManagement() {
        return f_getExternalAssetManagement(I_HeatingManagement.class);
    }

    public ChargePoint f_getChargePoint() {
        return p_chargePoint;
    }

    public void f_setChargePoint(ChargePoint chargePoint) {
        this.p_chargePoint = chargePoint;
    }

    public boolean f_isActive() {
        return v_isActive;
    }

    public double f_getInstalledPVPower_kW() {
        double installedPV_kW = f_getPVInsideMeasuredLoad_kW();
        for (EAProduction ea : c_productionAssets) {
            if (ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                installedPV_kW += ea.getCapacityElectric_kW();
            }
        }
        return installedPV_kW;
    }

    public double f_getPVInsideMeasuredLoad_kW() {
        Double initialPV_kW = v_scenarioMetaData.initialPV_kW;
        if (initialPV_kW == null || p_parentNodeElectric == null) {
            return 0.0;
        }
        if (p_parentNodeElectric.p_profileType == OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC
                || p_parentNodeElectric.p_profileType == OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_ON_VIRTUAL_GC) {
            return initialPV_kW;
        }
        return 0.0;
    }

    public double getCurrentInstalledBatteryCapacity_kWh() {
        if (p_batteryAsset != null) {
            return p_batteryAsset.getStorageCapacity_kWh();
        }
        else {
            return 0.0;
        }
    }

    public void f_updateFlexAssetFlows(EAFlex j_ea, double powerFraction_fr, TimeVariables timeVariables) {
        FlowPacket fp = j_ea.f_updateAllFlows(powerFraction_fr, timeVariables);
        f_addFlows(fp, j_ea);
    }

    public void f_setEnergyManagement(I_EnergyManagement energyManagement) {
        this.p_energyManagement = energyManagement;
    }

    public I_EnergyManagement f_getEnergyManagement() {
        return this.p_energyManagement;
    }

    public void f_setExternalAssetManagement(I_AssetManagement externalAssetManagement) {
        if (p_energyManagement == null) {
            p_energyManagement = new EnergyManagementDefault(this, energyModel.p_timeParameters);
        }
        this.p_energyManagement.setExternalAssetManagement(externalAssetManagement);
    }

    public <T extends I_AssetManagement> T f_getExternalAssetManagement(Class<T> assetManagementInterfaceType) {
        if (this.p_energyManagement != null) {
            return this.p_energyManagement.getExternalAssetManagement(assetManagementInterfaceType);
        } else {
            return null;
        }
    }

    public List<I_ProfileAsset> getAllProfileAssets() {
        List<I_ProfileAsset> allProfileAssets = new ArrayList<>(c_profileAssets);
        allProfileAssets.addAll(c_flexProfileAssets);
        return allProfileAssets;
    }

    void f_connectToJ_EAFlex(EAFlex j_ea, TimeParameters timeParameters) {
        c_flexAssets.add(j_ea);

        if (j_ea instanceof EAElectricVehicle ev) {
            if (p_chargePoint == null) {
                p_chargePoint = new ChargePoint(true, true);
            }
            c_vehicleAssets.add(ev);
            c_electricVehicles.add(ev);
            energyModel.c_EVs.add(ev);
            ev.setV2GActive(f_getV2GActive());
            // Connect triptracker that belongs to the EV
            f_connectTripTracker(ev, timeParameters);
        } else if (j_ea instanceof EAChargingSession chargingSession) {
            if (p_chargePoint == null) {
                p_chargePoint = new ChargePoint(true, true);
            }
            c_chargingSessions.add(chargingSession);
            chargingSession.setV2GActive(f_getV2GActive());
        } else if (j_ea instanceof EAConversion conversionAsset) {
            c_conversionAssets.add(conversionAsset);
            // Check if heating asset
            if (conversionAsset instanceof I_HeatingAsset) {
                c_heatingAssets.add(conversionAsset);
                if (conversionAsset instanceof EAConversionHeatPump) {
                    energyModel.c_ambientDependentAssets.add(conversionAsset);
                }
            } else if (conversionAsset instanceof EAConversionHob hob) {
                if (p_cookingTracker == null) {
                    int rowIndex = uniform_discr(2, 300);
                    p_cookingTracker = new ActivityTrackerCooking(
                            energyModel.p_cookingPatternCsv,
                            rowIndex,
                            hob,
                            timeParameters,
                            energyModel.p_timeVariables
                    );
                } else {
                    p_cookingTracker.setHob(hob);
                }
            } else if (conversionAsset instanceof EAConversionAirConditioner aircoAsset) {
                p_airco = aircoAsset;
                energyModel.c_ambientDependentAssets.add(aircoAsset);
            }
        } else if (j_ea instanceof EAStorage storageAsset) {
            c_storageAssets.add(storageAsset);
            energyModel.c_storageAssets.add(storageAsset);
            if (storageAsset instanceof EAStorageHeat heatStorage) {
                energyModel.c_ambientDependentAssets.add(heatStorage);
                if (heatStorage instanceof EABuilding buildingAsset) {
                    p_BuildingThermalAsset = buildingAsset;
                } else {
                    p_heatBuffer = heatStorage;
                }
            } else if (storageAsset instanceof EAStorageGas gasStorage) {
                p_gasBuffer = gasStorage;
            } else if (storageAsset instanceof EAStorageElectric battery) {
                p_batteryAsset = battery;
            }
        } else if (j_ea instanceof EAFlexProfile flexProfileAsset) {
            c_flexProfileAssets.add(flexProfileAsset);
        } else {
            throw new RuntimeException("Trying to connect GC with unrecognized EAFlex asset!");
        }
    }

    ActivityTrackerTrips f_getNewTripTracker(OL_EnergyAssetType assetType, TimeParameters timeParameters) {
        ActivityTrackerTrips tripTracker;
        if (assetType == OL_EnergyAssetType.ELECTRIC_TRUCK
                || assetType == OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK
                || assetType == OL_EnergyAssetType.HYDROGEN_TRUCK) {
            // Truck trip CSV has 7 valid rows.
            int rowIndex = uniform_discr(1, 7);
            tripTracker = new ActivityTrackerTrips(
                    energyModel.p_truckTripsCsv,
                    rowIndex,
                    timeParameters,
                    energyModel.p_timeVariables
            );
        } else if (assetType == OL_EnergyAssetType.PETROLEUM_FUEL_VAN
                || assetType == OL_EnergyAssetType.ELECTRIC_VAN
                || assetType == OL_EnergyAssetType.HYDROGEN_VAN) {
            // No mobility pattern for business vans available yet!! Falling
            // back to truck mobility pattern
            // Truck trip CSV (used for vans) has 7 valid rows.
            int rowIndex = uniform_discr(1, 7);
            tripTracker = new ActivityTrackerTrips(
                    energyModel.p_truckTripsCsv,
                    rowIndex,
                    timeParameters,
                    energyModel.p_timeVariables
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
                    energyModel.p_householdTripsCsv,
                    rowIndex,
                    timeParameters,
                    energyModel.p_timeVariables
            );
        } else {
            throw new RuntimeException("Trying to get a new trip tracker for an unsupported vehicle type");
        }

        return tripTracker;
    }

    void f_connectToJ_EAFixed(EAFixed j_ea, TimeParameters timeParameters) {
        c_fixedAssets.add(j_ea);

        if (j_ea instanceof EAFuelVehicle fuelVehicle) {
            c_vehicleAssets.add(fuelVehicle);

            if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.PETROLEUM_FUEL) {
                c_petroleumFuelVehicles.add(fuelVehicle);
            } else if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.HYDROGEN) {
                c_hydrogenVehicles.add(fuelVehicle);
            } else {
                traceln("Warning! f_connectToJ_EAFixed found a fuelVehicle with unknown energy carrier.");
            }
            // Connect triptracker that belongs to the vehicle
            f_connectTripTracker(fuelVehicle, timeParameters);
        } else if (j_ea instanceof EAProfile profileAsset) {
            c_profileAssets.add(profileAsset);
            if (profileAsset.getAssetFlowCategory() == OL_AssetFlowCategories.hotWaterConsumption_kW) {
                p_DHWAsset = profileAsset;
            }
            if (profileAsset instanceof EAConsumption consumptionAsset) {
                c_consumptionAssets.add(consumptionAsset);
            } else if (profileAsset instanceof EAProduction productionAsset) {
                c_productionAssets.add(productionAsset);
            } else if (profileAsset instanceof EAPetroleumFuelTractor tractor) {
            }
        } else {
            throw new RuntimeException("Trying to connect GC with unrecognized EAFixed asset!");
        }
    }

    public void f_checkConfiguration() {
        if (c_flexAssets.size() > 0) {
            if (p_energyManagement != null) {
                p_energyManagement.checkConfiguration(c_flexAssets);
            } else {
                throw new RuntimeException("GC: " + p_gridConnectionID + " has flex assets, without an EMS");
            }
        }
    }

    void f_removeTheJ_EAFixed(EAFixed j_ea) {
        c_fixedAssets.remove(j_ea);

        if (j_ea instanceof EAFuelVehicle fuelVehicle) {
            c_vehicleAssets.remove(fuelVehicle);

            if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.PETROLEUM_FUEL) {
                c_petroleumFuelVehicles.remove(fuelVehicle);
            } else if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.HYDROGEN) {
                c_hydrogenVehicles.remove(fuelVehicle);
            } else {
                traceln("Warning! f_removeTheJ_EAFixed found a fuelVehicle with unknown energy carrier.");
            }

            ActivityTrackerTrips tripTracker = fuelVehicle.getTripTracker();
            c_tripTrackers.remove(tripTracker);
            fuelVehicle.setTripTracker(null);
        } else if (j_ea instanceof EAProfile profileAsset) {
            c_profileAssets.remove(profileAsset);
            if (profileAsset.getAssetFlowCategory() == OL_AssetFlowCategories.hotWaterConsumption_kW) {
                p_DHWAsset = null;
            }
            if (profileAsset instanceof EAConsumption consumptionAsset) {
                c_consumptionAssets.remove(consumptionAsset);
            } else if (profileAsset instanceof EAProduction productionAsset) {
                c_productionAssets.remove(productionAsset);
            }
        }
    }

    void f_removeTheJ_EAFlex(EAFlex j_ea) {
        c_flexAssets.remove(j_ea);

        if (j_ea instanceof EAElectricVehicle ev) {
            c_vehicleAssets.remove(ev);
            c_electricVehicles.remove(ev);
            energyModel.c_EVs.remove(ev);
            if (p_chargePoint.isRegistered(ev)) {
                p_chargePoint.deregisterChargingRequest(ev);
            }
            ActivityTrackerTrips tripTracker = ev.getTripTracker();
            c_tripTrackers.remove(tripTracker);
            ev.setTripTracker(null);
        } else if (j_ea instanceof EAChargingSession chargeSession) {
            c_chargingSessions.remove(chargeSession);
            if (p_chargePoint.isRegistered(chargeSession)) {
                p_chargePoint.deregisterChargingRequest(chargeSession);
            }
        } else if (j_ea instanceof EAConversion) {
            c_conversionAssets.remove((EAConversion) j_ea);
            // Check if heating asset
            if (j_ea instanceof I_HeatingAsset) {
                c_heatingAssets.remove(j_ea);
                // Special Heating Assets
                if (j_ea instanceof EAConversionHeatPump) {
                    energyModel.c_ambientDependentAssets.remove(j_ea);
                } else if (j_ea instanceof EAConversionGasCHP) {
                }
            } else if (j_ea.getEAType() == OL_EnergyAssetType.GAS_HOB
                    || j_ea.getEAType() == OL_EnergyAssetType.ELECTRIC_HOB) {
                p_cookingTracker = null;
            } else if (j_ea instanceof EAConversionElectrolyser) {
            } else if (j_ea instanceof EAConversionAirConditioner) {
                p_airco = null;
                energyModel.c_ambientDependentAssets.remove(j_ea);
            }
        } else if (j_ea instanceof EAStorage) {
            c_storageAssets.remove((EAStorage) j_ea);
            energyModel.c_storageAssets.remove((EAStorage) j_ea);
            if (j_ea instanceof EAStorageHeat) {
                energyModel.c_ambientDependentAssets.remove(j_ea);
                if (j_ea.getEAType() == OL_EnergyAssetType.BUILDINGTHERMALS) {
                    p_BuildingThermalAsset = null;
                } else {
                    p_heatBuffer = null;
                }
            } else if (j_ea instanceof EAStorageGas) {
                p_gasBuffer = null;
            } else if (j_ea instanceof EAStorageElectric) {
                p_batteryAsset = null;
            }
        } else if (j_ea instanceof EAFlexProfile flexProfileAsset) {
            c_flexProfileAssets.remove(flexProfileAsset);
        }
    }

    void f_connectTripTracker(I_Vehicle vehicle, TimeParameters timeParameters) {
        ActivityTrackerTrips tripTracker = vehicle.getTripTracker();
        // TODO: Needs a refactor, this code that creates a triptracker is very different from the rest
        // of the functionality of connect to j_ea. However the trip CSVs make it awkward to place it in
        // the constructor of the asset.
        if (tripTracker == null) {
            // Only provide new tripTracker when vehicle doesn't have it yet!
            OL_EnergyAssetType assetType = ((EA) vehicle).getEAType();
            tripTracker = f_getNewTripTracker(assetType, timeParameters);
            vehicle.setTripTracker(tripTracker);
            tripTracker.prepareNextActivity(vehicle, energyModel.p_timeVariables, p_chargePoint);
        } else if (vehicle.getAvailability() && vehicle instanceof EAElectricVehicle ev) {
            // EAElectricVehicle that already has triptracker, but still needs to prepare next trip
            // to determine chargedeadline.
            tripTracker.prepareNextActivity(vehicle, energyModel.p_timeVariables, p_chargePoint);
        }
        c_tripTrackers.add(tripTracker);
    }

    public void f_removeExternalAssetManagement(Class<? extends I_AssetManagement> assetManagementInterfaceType) {
        if (this.p_energyManagement != null) {
            this.p_energyManagement.removeExternalAssetManagement(assetManagementInterfaceType);
        }
    }

    public boolean f_isAssetManagementActive(Class<? extends I_AssetManagement> assetManagementInterfaceType) {
        if (this.p_energyManagement != null) {
            return this.p_energyManagement.isAssetManagementActive(assetManagementInterfaceType);
        } else {
            return false;
        }
    }

    public double[] f_getFixedAssetForecast(
            double timeOfIntervalStart,
            double timeOfIntervalEnd,
            OL_EnergyCarriers energyCarrier,
            TimeParameters timeParameters
    ) {
        switch (energyCarrier) {
            case ELECTRICITY:
                return f_getFixedAssetForecast_Electricity(timeOfIntervalStart, timeOfIntervalEnd, timeParameters);
            case HEAT:
                return f_getFixedAssetForecast_Heat(timeOfIntervalStart, timeOfIntervalEnd, timeParameters);
            default:
                throw new RuntimeException(
                        "Trying to get the fixed asset balance interval for an unsupported energy carrier!"
                );
        }
    }

    private double[] f_getFixedAssetForecast_Electricity(
            double forecastStartTime_h,
            double forecastEndTime_h,
            TimeParameters timeParameters
    ) {
        double timeWindow_h = forecastEndTime_h - forecastStartTime_h;
        int numberOfTimeSteps = roundToInt(timeWindow_h / timeParameters.getTimeStep_h());
        double[] nettoBalance_kW = new double[numberOfTimeSteps];

        if (!v_isActive) {
            return nettoBalance_kW;
        }
        // Default profiles
        for (EAProfile electricityProfile :
                findAll(c_profileAssets, profile -> profile.getEnergyCarrier() == OL_EnergyCarriers.ELECTRICITY)) {
            nettoBalance_kW = LUXMath.addArrays(
                    nettoBalance_kW,
                    electricityProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h)
            );
        }
        if (f_getExternalAssetManagement(I_FlexProfileManagement.class) instanceof FlexProfileManagementDefault) {
            for (EAFlexProfile electricityFlexProfile : findAll(c_flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.ELECTRICITY)) {
                nettoBalance_kW = LUXMath.addArrays(nettoBalance_kW, electricityFlexProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h));
            }
        }

        List<I_ProfileAsset> heatProfiles = new ArrayList<>(findAll(c_profileAssets, profile -> profile.getEnergyCarrier() == OL_EnergyCarriers.HEAT
                && profile.getEAType() != OL_EnergyAssetType.PHOTOTHERMAL));
        // Default controlled flexprofiles are played unshifted, so they are as fixed as the default profiles.
        if (f_getExternalAssetManagement(I_FlexProfileManagement.class) instanceof FlexProfileManagementDefault) {
            heatProfiles.addAll(findAll(c_flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.HEAT));
        }
        // -> Need to subtract photo thermal from hot water demand and throw away the remaining pt (?),
        // and what about a (hot water) buffer ?
        // -> May need a seperate 'hotwater' electricity consumption forecaster, that keeps buffer and
        // pt in mind.
        // if(heatProfiles.size() > 0 && (f_getCurrentHeatingType() ==
        // OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP || f_getCurrentHeatingType() ==
        // OL_GridConnectionHeatingType.ELECTRIC_HEATER) && !f_getHeatingTypeIsGhost()) {
        if (heatProfiles.size() > 0
                && (f_getCurrentHeatingType() == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
                || c_heatingAssets.get(0) instanceof EAConversionElectricHeater)
                && !f_getHeatingTypeIsGhost()) {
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
            EAConversion heatingAsset = c_heatingAssets.get(0);
            double[] invEfficiency = new double[numberOfTimeSteps];
            if (heatingAsset instanceof EAConversionElectricHeater electricHeater) {
                Arrays.fill(invEfficiency, 1.0 / electricHeater.getEta_r());
            } else if (heatingAsset instanceof EAConversionHeatPump heatPump) {
                // Todo -> Make work for other ambient temp types!
                ProfilePointer ambientTemperatures = this.energyModel.pp_ambientTemperature_degC;
                for (int i = 0; i < numberOfTimeSteps; i++) {
                    invEfficiency[i] = 1.0 / heatPump.calculateCOP(
                            heatPump.getOutputTemperature_degC(),
                            ambientTemperatures.getValue(forecastStartTime_h + i * timeParameters.getTimeStep_h())
                    );
                }
            }
            nettoBalance_kW = LUXMath.addArrays(nettoBalance_kW, LUXMath.multiplyArrays(heatPower_kW, invEfficiency));
        }
        return nettoBalance_kW;
    }

    private double[] f_getFixedAssetForecast_Heat(
            double forecastStartTime_h,
            double forecastEndTime_h,
            TimeParameters timeParameters
    ) {
        double timeWindow_h = forecastEndTime_h - forecastStartTime_h;
        int numberOfTimeSteps = roundToInt(timeWindow_h / timeParameters.getTimeStep_h());
        double[] nettoBalance_kW = new double[numberOfTimeSteps];

        if (!v_isActive) {
            return nettoBalance_kW;
        }
        // Default profiles
        for (EAProfile heatProfile :
                findAll(c_profileAssets, profile -> profile.getEnergyCarrier() == OL_EnergyCarriers.HEAT)) {
            nettoBalance_kW = LUXMath.addArrays(
                    nettoBalance_kW,
                    heatProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h)
            );
        }
        // Default controlled flexprofiles
        if (f_getExternalAssetManagement(I_FlexProfileManagement.class) instanceof FlexProfileManagementDefault) {
            for (EAFlexProfile heatFlexProfile :
                    findAll(c_flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.HEAT)) {
                nettoBalance_kW = LUXMath.addArrays(
                        nettoBalance_kW,
                        heatFlexProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h)
                );
            }
        }

        return nettoBalance_kW;
    }
}
