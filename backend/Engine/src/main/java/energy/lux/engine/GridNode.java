package energy.lux.engine;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;
import static java.lang.Math.max;
import static java.lang.Math.min;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.Accumulator;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargingManagementGridBalancing;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.GISUtil;
import energy.lux.engine.utils.LUXMath;
import java.awt.Color;
import java.lang.reflect.*;
import java.util.*;

public class GridNode extends Agent {
    public EnergyModel energyModel;
    public AgentLink connections = new AgentLink();
    public DataSet liveLoad_kW;
    public DataSet liveCapacitySupply_kW;
    public DataSet liveCapacityDemand_kW;
    public DataSet totalLoad_kW;
    public DataSet summerWeekLoad_kW;
    public DataSet winterWeekLoad_kW;
    public boolean congested = false;
    public String congestionMode = "No congestion atm";
    public double peakLoadAbsolute_kW = 0;
    public double loadFactor_fr = 0;
    public double averageAbsoluteLoadElectricity_kW = 0;
    public double timeOfPeakPositiveLoadFiltered_h;
    public double currentLoadElectricityLowPassed_kW = 0;
    public double lowPassFactor_fr =
            min(
            // min(1, 0.8 * energyModel.timeStep_h), is there an initialisation function
    1,
            0.8 * 0.25);
    public double peakLoadFilteredElectricity_kW = 0;
    public double timeOfPeakLoadFiltered_h;
    public double peakPositiveLoadElectricity_kW = 0;
    public double peakNegativeLoadElectricity_kW = 0;
    public double timeOfPeakNegativeLoadFiltered_h;
    public double currentCongestionPrice_eurpkWh;
    public double filteredLoadCongestionPricing_kW;
    public double // min(1, 0.25 * energyModel.timeStep_h), is there an initialisation
    // min(1, 0.25 * energyModel.timeStep_h), is there an initialisation
    lowPassFactorCongestionPricing_fr = min(1, 0.25 * 0.25);
    public double totalTimeOverloaded_h = 0;
    public double annualExcessImport_MWh = 0;
    public double annualExcessExport_MWh = 0;
    public double summerWeekExcessImport_MWh = 0;
    public double summerWeekExcessExport_MWh = 0;
    public double winterWeekExcessImport_MWh = 0;
    public double winterWeekExcessExport_MWh = 0;
    public double daytimeExcessImport_MWh = 0;
    public double daytimeExcessExport_MWh = 0;
    public double nighttimeExcessImport_MWh = 0;
    public double nighttimeExcessExport_MWh = 0;
    public double weekdayExcessImport_MWh = 0;
    public double weekdayExcessExport_MWh = 0;
    public double weekendExcessImport_MWh = 0;
    public double weekendExcessExport_MWh = 0;
    public Accumulator annualElectricityBalanceAccumulator_kW;
    // PHASE2: was `= new Accumulator(true, energyModel.timeStep_h, 8760)` — an eager field
    // initializer
    // that dereferences the container link `energyModel` during `new GridNode()`, before the loader
    // sets it
    // (AnyLogic injects the container link before field inits; the headless port cannot). dynamicLineRatingAccumulator_kW
    // is DEAD
    // (only a commented-out usage at line ~278; DLR/dynamic-line-rating is disabled), so declare it
    // lazily
    // like the sibling annualElectricityBalanceAccumulator_kW (line 123). Faithful: never read in the active
    // calc.
    public Accumulator dynamicLineRatingAccumulator_kW;
    public double currentLoad_kW;
    public double totalImport_MWh;
    public double totalExport_MWh;
    public double summerWeekImport_MWh;
    public double summerWeekExport_MWh;
    public double winterWeekImport_MWh;
    public double winterWeekExport_MWh;
    public double daytimeImport_MWh = 0;
    public double daytimeExport_MWh = 0;
    public double weekdayImport_MWh = 0;
    public double weekdayExport_MWh = 0;
    public double nighttimeImport_MWh = 0;
    public double nighttimeExport_MWh = 0;
    public double weekendImport_MWh = 0;
    public double weekendExport_MWh = 0;
    public double currentChargingPowerBalancingThisGridNode_kW = 0;
    public int currentNumberOfChargeRequestsBalancingThisGridNode = 0;
    public double nextNumberOfChargingChargePoints;
    public double lowPassedLoadFilter_kW = 0;
    public Accumulator annualHeatBalanceAccumulator_kW;
    public double currentLoss_kW = 0;
    public String gridNodeID;
    public String parentNodeID;
    public OL_GridNodeType nodeType;
    public OL_HeatNodeType heatNodeType;
    public OL_EnergyCarriers energyCarrier;
    public double capacity_kW;
    public EAStorageHeat transportBuffer;
    public GridOperator ownerGridOperator;
    public String gridNodeOwnerID;
    public boolean transportBufferValid;
    public double longitude;
    public double latitude;
    public GISObject gisObject;
    public String serviceAreaGisRegionString;
    public String description;
    public boolean realCapacityAvailable;
    public Color uniqueColor;
    public Color defaultLineColor;
    public Color defaultFillColor;
    public double originalCapacity_kW;
    public OL_GridNodeProfileLoaderType profileType = OL_GridNodeProfileLoaderType.NO_PROFILE;
    // PHASE2B port-gap fix: AnyLogic GridNode param profileType defaults to NO_PROFILE
    // (GridNode/Variables.xml). The extractor dropped the default -> null. Load-bearing: the demand
    // creators gate their electricity attach on `gridNodeProfileLoaderType == NO_PROFILE`; a null
    // here
    // (demo nodes carry no profile data) would silently suppress ALL company/house electricity
    // demand.
    public double heatLossFactorDistribution_kW;
    public double heatLossFactorTransport_kWpm;
    public ArrayList<GridConnection> connectedGridConnections = new ArrayList<>();
    public ArrayList<EnergyCoop> energyCoops = new ArrayList<>();
    public ArrayList<GridNode> connectedGridNodes = new ArrayList<>();

    // ---- AdditionalClassCode ----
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

    // ---- Functions ----
    void connectToParentNode() {
        GridNode myParentNode = findFirst(energyModel.gridNodes, p -> p.gridNodeID.equals(parentNodeID));
        if (myParentNode instanceof GridNode) {
            // superConnection.connectTo(myParentNode);
            myParentNode.connectToChild(this);
        }

        GridOperator myParentGridOperator =
                findFirst(energyModel.gridOperators, p -> p.actorID.equals(gridNodeOwnerID));
        if (myParentGridOperator instanceof GridOperator) {
            ownerGridOperator = myParentGridOperator;
            // superConnection.connectTo(myParentGridOperator);
            myParentGridOperator.connectToChild(this, energyCarrier);
        }
    }

    public void connectToChild(Agent connectingChildNode) {
        // subConnections.connectTo(connectingChildNode);
        if (connectingChildNode instanceof GridNode) {
            connectedGridNodes.add((GridNode) connectingChildNode);
        }

        if (connectingChildNode instanceof GridConnection) {
            connectedGridConnections.add((GridConnection) connectingChildNode);
        }

        if (connectingChildNode instanceof EnergyCoop) {
            energyCoops.add((EnergyCoop) connectingChildNode);
        }
        /*if( connectingChildNode instanceof EnergyAsset ) {
    	EA ea = (EA) connectingChildNode;
    	connectedEnergyAssets.add(ea);
    	if (ea instanceof EAConsumption) {
    		connectedConsumptionAssets.add((EAConsumption)ea);
    	} else if (ea instanceof EAProduction ) {
    		connectedProductionAssets.add((EAProduction)ea);
    	} else if (ea instanceof EAStorage ) {
    		connectedStorageAssets.add((EAStorage)ea);
    		if (ea instanceof EAStorageHeat) {
    			transportBuffer = (EAStorageHeat)ea;
    		}
    	} else if (ea instanceof EAConversion) {
    		connectedConversionAssets.add((EAConversion)ea);
    //	if (EA.ea instanceof EAConversionGasBurner || EA.ea instanceof EAConversionHeatPump || EA.ea instanceof EAConversionHeatDeliverySet ) {
    	//	heatingAsset = EA;
    //		//traceln("heatingAsset class " + spaceHeatingAsset.getClass().toString());
    //	}
    	} else {
    		traceln("connectToChild in EnergyAsset: Exception! EnergyAsset " + connectingChildNode.getId() + " is of unknown type or null! ");
    	}
    }*/
    }

    void nodeMetering(TimeVariables timeVariables, TimeParameters timeParameters, boolean isRapidRun) {
        // averageAbsoluteLoadElectricity_kW = ( electricityDrawn_kWh + electricityDelivered_kWh )
        // / energyModel.time_h;
        // loadFactor_fr = averageAbsoluteLoadElectricity_kW /
        // abs(peakLoadAbsoluteElectricity_kW);
        if (isRapidRun) {
            /*if (energyModel.enableDynamicLineRating) {
      	annualElectricityBalanceAccumulator_kW.addStep(100*currentLoadElectricity_kW/ (capacity_kW * energyModel.currentDynamicLineRatingFactor_fr));
      	//dynamicLineRatingAccumulator_kW.addStep( capacity_kW * energyModel.currentDynamicLineRatingFactor_fr);
      } else {
      	annualElectricityBalanceAccumulator_kW.addStep(currentLoadElectricity_kW;
      }*/
            if (((Double) currentLoad_kW).isNaN()) {
                traceln("currentLoad_kW is NaN! On GridNode %s, time %s h", this, timeVariables.getTime_h());
            }

            if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                annualElectricityBalanceAccumulator_kW.addStep(currentLoad_kW);
            } else if (energyCarrier == OL_EnergyCarriers.HEAT) {
                annualHeatBalanceAccumulator_kW.addStep(currentLoad_kW);
            }

            double currentImport_MWh = max(0, currentLoad_kW) * timeParameters.getTimeStep_h() / 1000;
            double currentExport_MWh = max(0, -currentLoad_kW) * timeParameters.getTimeStep_h() / 1000;
            double currentExcessImport_MWh =
                    max(0, currentLoad_kW - capacity_kW) * timeParameters.getTimeStep_h() / 1000;
            double currentExcessExport_MWh =
                    max(0, -currentLoad_kW - capacity_kW) * timeParameters.getTimeStep_h() / 1000;

            totalImport_MWh += currentImport_MWh;
            totalExport_MWh += currentExport_MWh;
            annualExcessImport_MWh += currentExcessImport_MWh;
            annualExcessExport_MWh += currentExcessExport_MWh;
            // Year
            if (timeVariables.getTime_h() % 1 == 0) {
                totalLoad_kW.add(timeVariables.getTime_h(), currentLoad_kW);
            }
            // SummerWeek
            if (timeVariables.isSummerWeek()) {
                summerWeekImport_MWh += currentImport_MWh;
                summerWeekExport_MWh += currentExport_MWh;
                summerWeekExcessImport_MWh += currentExcessImport_MWh;
                summerWeekExcessExport_MWh += currentExcessExport_MWh;

                summerWeekLoad_kW.add(timeVariables.getSimulationTime_h(), currentLoad_kW);
            }
            // Winterweek
            if (timeVariables.isWinterWeek()) {
                winterWeekImport_MWh += currentImport_MWh;
                winterWeekExport_MWh += currentExport_MWh;
                winterWeekExcessImport_MWh += currentExcessImport_MWh;
                winterWeekExcessExport_MWh += currentExcessExport_MWh;

                winterWeekLoad_kW.add(timeVariables.getSimulationTime_h(), currentLoad_kW);
            }
            // Daytime
            if (timeVariables.isDaytime()) {
                daytimeImport_MWh += currentImport_MWh;
                daytimeExport_MWh += currentExport_MWh;
                daytimeExcessImport_MWh += currentExcessImport_MWh;
                daytimeExcessExport_MWh += currentExcessExport_MWh;
            }
            // Weekdays
            if (timeVariables.isWeekday()) {
                // Simulation starts on a Thursday, hence the +3 day offset on time_h
                weekdayImport_MWh += currentImport_MWh;
                weekdayExport_MWh += currentExport_MWh;
                weekdayExcessImport_MWh += currentExcessImport_MWh;
                weekdayExcessExport_MWh += currentExcessExport_MWh;
            }
        } else {
            liveCapacitySupply_kW.add(timeVariables.getTime_h(), -capacity_kW);
            liveCapacityDemand_kW.add(timeVariables.getTime_h(), capacity_kW);
            liveLoad_kW.add(timeVariables.getTime_h(), currentLoad_kW);
        }
    }

    public void setCongestionTariff(double price_eurpkWh) {
        for (GridConnection gc : connectedGridConnections) {
            // traceln("Gc "+ gc.toString() + ", price "+ price_eurpkWh + ", allowance "+ allowance_kW
            // +".");
            gc.owner.currentNodalPrice_eurpkWh = price_eurpkWh;
        }
        for (EnergyCoop e : energyCoops) {
            e.currentNodalPrice_eurpkWh = price_eurpkWh;
        }
    }

    void calculateEnergyBalance(TimeVariables timeVariables, TimeParameters timeParameters, boolean isRapidRun) {
        sumLoads();
        // Low-pass filtered grid load
        // double lowPassFraction = min(1,1*1.2*energyModel.timeStep_h); // smaller value results in
        // more filtering
        if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            currentLoadElectricityLowPassed_kW += lowPassFactor_fr * (currentLoad_kW - currentLoadElectricityLowPassed_kW);
            filteredLoadCongestionPricing_kW += lowPassFactorCongestionPricing_fr * (currentLoad_kW - filteredLoadCongestionPricing_kW);
        }
        if (isRapidRun) {
            if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                if (abs(currentLoadElectricityLowPassed_kW) > capacity_kW) {
                    // traceln("Overloaded gridNode %s! %s kW", gridNodeID,
                    // abs(currentLoadElectricityLowPassed_kW));
                    totalTimeOverloaded_h += timeParameters.getTimeStep_h();
                }
                if (abs(currentLoadElectricityLowPassed_kW) > abs(peakLoadFilteredElectricity_kW)) {
                    // store maximum absolute load, but retain
                    // sign!
                    peakLoadFilteredElectricity_kW = (currentLoadElectricityLowPassed_kW);
                    timeOfPeakLoadFiltered_h = timeVariables.getTime_h();
                }
                if (currentLoadElectricityLowPassed_kW < peakNegativeLoadElectricity_kW) {
                    // store peak negative load and time
                    peakNegativeLoadElectricity_kW = currentLoadElectricityLowPassed_kW;
                    timeOfPeakNegativeLoadFiltered_h = timeVariables.getTime_h();
                }
                if (currentLoadElectricityLowPassed_kW > peakPositiveLoadElectricity_kW) {
                    // store peak positive load and time
                    peakPositiveLoadElectricity_kW = currentLoadElectricityLowPassed_kW;
                    timeOfPeakPositiveLoadFiltered_h = timeVariables.getTime_h();
                }
            }

            if (abs(currentLoad_kW) > abs(peakLoadAbsolute_kW)) {
                // store maximum absolute load, but retain sign!
                peakLoadAbsolute_kW = currentLoad_kW;
                // timeOfPeakLoad_h = energyModel.time_h;
            }
        } else {
            liveLoad_kW.update();
            liveCapacityDemand_kW.update();
            liveCapacitySupply_kW.update();
        }
        /*
    if (energyType.equals(OL_EnergyCarriers.HEAT) & transportBufferValid ) { // Thermal load unbalance goes into transportBuffer
    //	double powerFraction_fr = Double.isNaN( -currentLoadHeat_kW / transportBuffer.getHeatCapacity_kW() )? 0 : -currentLoadHeat_kW / transportBuffer.getHeatCapacity_kW();
    	//traceln("GridNode Heat currentLoadHeat_kW: %s", currentLoadHeat_kW);
    	double powerFraction_fr = -currentLoadHeat_kW / transportBuffer.getHeatCapacity_kW();

    	//transportBuffer.operate(powerFraction_fr);
    	//traceln("DistrictHeating network heatcapacity = "+ transportBuffer.getHeatCapacity_kW()+" kW, water temperature " + transportBuffer.getCurrentTemperature() + " deg C, buffer power fraction " + powerFraction_fr * 100 + " %, transportbuffer HeatCapacity_kW " + transportBuffer.getHeatCapacity_kW());
    	transportBuffer.updateAllFlows(powerFraction_fr);
    	//traceln("DistrictHeating Grid temperature: %s degC", transportBuffer.getCurrentTemperature());
    	//traceln("DistrictHeating network water temperature " + transportBuffer.getCurrentTemperature() + " deg C, buffer power fraction " + powerFraction_fr * 100 + " %, transportbuffer HeatCapacity_kW " + transportBuffer.getHeatCapacity_kW());
    } else if(abs(currentLoadHeat_kW)>0.001) {
    	traceln("Non-zero heat-load on district heating network without valid transport buffer!");
    }
    */
        // traceln("GridNode " + gridNodeID + " update at time " + time(HOUR));
        nodeMetering(timeVariables, timeParameters, isRapidRun);

        getCurrentChargingInformation(timeParameters);
    }

    void resetStates(TimeParameters timeParameters) {
        // Current status
        currentLoad_kW = 0;
        currentLoadElectricityLowPassed_kW = 0;
        congested = false;
        currentCongestionPrice_eurpkWh = 0;
        filteredLoadCongestionPricing_kW = 0;
        // Performance variables
        peakLoadAbsolute_kW = 0;
        // averageAbsoluteLoadElectricity_kW = 0;
        // loadFactor_fr = 0;
        timeOfPeakLoadFiltered_h = 0;
        timeOfPeakNegativeLoadFiltered_h = 0;
        timeOfPeakPositiveLoadFiltered_h = 0;
        peakPositiveLoadElectricity_kW = 0;
        peakNegativeLoadElectricity_kW = 0;
        peakLoadFilteredElectricity_kW = 0;
        timeOfPeakLoadFiltered_h = 0;
        totalTimeOverloaded_h = 0;

        totalImport_MWh = 0;
        totalExport_MWh = 0;
        annualExcessImport_MWh = 0;
        annualExcessExport_MWh = 0;

        summerWeekImport_MWh = 0;
        summerWeekExport_MWh = 0;
        summerWeekExcessImport_MWh = 0;
        summerWeekExcessExport_MWh = 0;

        winterWeekImport_MWh = 0;
        winterWeekExport_MWh = 0;
        winterWeekExcessImport_MWh = 0;
        winterWeekExcessExport_MWh = 0;

        daytimeImport_MWh = 0;
        daytimeExport_MWh = 0;
        daytimeExcessImport_MWh = 0;
        daytimeExcessExport_MWh = 0;

        nighttimeImport_MWh = 0;
        nighttimeExport_MWh = 0;
        nighttimeExcessImport_MWh = 0;
        nighttimeExcessExport_MWh = 0;

        weekdayImport_MWh = 0;
        weekdayExport_MWh = 0;
        weekdayExcessImport_MWh = 0;
        weekdayExcessExport_MWh = 0;

        weekendImport_MWh = 0;
        weekendExport_MWh = 0;
        weekendExcessImport_MWh = 0;
        weekendExcessExport_MWh = 0;
        // Reset Accumulators
        annualElectricityBalanceAccumulator_kW = new Accumulator(
                true,
                timeParameters.getTimeStep_h(),
                timeParameters.getRunDuration_h()
        );
        annualHeatBalanceAccumulator_kW = new Accumulator(
                true,
                timeParameters.getTimeStep_h(),
                timeParameters.getRunDuration_h()
        );
        // annualElectricityBalanceAccumulator_kW.reset();
    }

    void calculateKeyPerformanceIndicators() {
        // Calcs nighttime
        nighttimeImport_MWh = totalImport_MWh - daytimeExcessImport_MWh;
        nighttimeExport_MWh = totalExport_MWh - daytimeExcessExport_MWh;
        nighttimeExcessImport_MWh = annualExcessImport_MWh - daytimeExcessImport_MWh;
        nighttimeExcessExport_MWh = annualExcessExport_MWh - daytimeExcessExport_MWh;
        // Calcs weekend
        weekendImport_MWh = totalImport_MWh - weekdayImport_MWh;
        weekendExport_MWh = totalExport_MWh - weekdayExport_MWh;
        weekendExcessImport_MWh = annualExcessImport_MWh - weekdayExcessImport_MWh;
        weekendExcessExport_MWh = annualExcessExport_MWh - weekdayExcessExport_MWh;
    }

    public ArrayList<GridNode> getConnectedGridNodes() {
        if (energyModel.isInitialized) {
            return this.connectedGridNodes;
        } else {
            throw new RuntimeException("GridNode getConnectedGridNodes is not available before initialization.");
        }
    }

    public ArrayList<GridConnection> getConnectedGridConnections() {
        if (energyModel.isInitialized) {
            return this.connectedGridConnections;
        } else {
            throw new RuntimeException(
                    "GridNode getConnectedGridConnections is not available before initialization."
            );
        }
    }

    void initializeGridnode() {
        // PHASE2 port-gap fix: the six live-mode chart DataSets (liveLoad_kW/…/totalLoad_kW/
        // summerWeekLoad_kW/winterWeekLoad_kW, declared at fields 60-65) are chart datasets
        // AnyLogic
        // auto-creates from Level.level.xml; the extractor left them null. nodeMetering writes
        // totalLoad_kW
        // (hourly) and the week sets UNCONDITIONALLY (no rapid-run guard, unlike
        // GC.connectionMetering), so they
        // must be non-null. They are live-UI only — NOT part of the rapid-run results (RapidRunData)
        // — so the
        // ring-buffer capacity is not result-affecting. Sized to hold a year/week without wrapping.
        if (totalLoad_kW == null) {
            // The live load keeps the last week, as the live data of a connection does.
            int liveWeekSteps = roundToInt(168 / energyModel.timeParameters.getTimeStep_h());
            totalLoad_kW = new DataSet(8760);
            summerWeekLoad_kW = new DataSet(700);
            winterWeekLoad_kW = new DataSet(700);
            liveLoad_kW = new DataSet(liveWeekSteps);
            liveCapacitySupply_kW = new DataSet(liveWeekSteps);
            liveCapacityDemand_kW = new DataSet(liveWeekSteps);
        }

        originalCapacity_kW = capacity_kW;
        /*
    if ( energyType == OL_EnergyCarriers.HEAT ) {
    	double capacityHeat_kW = 1000000;
    	double lossFactor_WpK = 10000;
    	double heatCapacity_JpK = 10000 * 3.6e6;
    	double InitialStateOfCharge_degC = 60;
    	double soilTemperature_degC = energyModel.undergroundTemperature_degC;
    	transportBuffer = new EAStorageHeat(null, OL_EAStorageTypes.HEATBUFFER, capacityHeat_kW, lossFactor_WpK, energyModel.timeStep_h, InitialStateOfCharge_degC, 10.0, 90.0, InitialStateOfCharge_degC, heatCapacity_JpK, "AIR" );
    	transportBuffer.updateAmbientTemperature(soilTemperature_degC);
    	transportBufferValid = true;
    	energyModel.energyAssets.add(transportBuffer);
    	energyModel.storageAssets.add(transportBuffer);
    }*/
    }

    public List<GridNode> getLowerLevelConnectedGridNodes() {
        if (energyModel.isInitialized) {
            List<GridNode> allConnectedGridNodes = new ArrayList<GridNode>();

            for (GridNode GN : connectedGridNodes) {
                allConnectedGridNodes.addAll(GN.getAllConnectedGridNodesRecursion(new ArrayList<GridNode>()));
            }

            return allConnectedGridNodes;
        } else {
            throw new RuntimeException(
                    "GridNode getLowerLevelConnectedGridNodes is not available before initialization."
            );
        }
    }

    private List<GridNode> getAllConnectedGridNodesRecursion(List<GridNode> allConnectedGridNodes) {
        // Add to collection
        allConnectedGridNodes.add(this);
        // Recursive loop (repeat this function till bottom)
        if (connectedGridNodes.size() == 0) {
            return allConnectedGridNodes;
        } else {
            for (GridNode GN : connectedGridNodes) {
                GN.getAllConnectedGridNodesRecursion(allConnectedGridNodes);
                // allConnectedGridNodes.addAll(GN.getAllConnectedGridNodes(allConnectedGridNodes));
            }
            return allConnectedGridNodes;
        }
    }

    public ArrayList<GridConnection> getAllLowerLevelConnectedGridConnections() {
        if (energyModel.isInitialized) {
            ArrayList<GridConnection> allLowerLevelConnectedGridConnections = new ArrayList<GridConnection>();

            for (GridNode GN : getLowerLevelConnectedGridNodes()) {
                allLowerLevelConnectedGridConnections.addAll(GN.getConnectedGridConnections());
            }

            allLowerLevelConnectedGridConnections.addAll(this.connectedGridConnections);

            return allLowerLevelConnectedGridConnections;
        } else {
            throw new RuntimeException(
                    "GridNode getAllLowerLevelConnectedGridConnections is not available before initialization."
            );
        }
    }

    public LoadDurationCurves getDuurkrommes(TimeParameters timeParameters) {
        return new LoadDurationCurves(annualElectricityBalanceAccumulator_kW.getTimeSeries_kW(), timeParameters);
    }

    public DataSet getPeakImportWeekDataSet(TimeParameters timeParameters) {
        Accumulator annualBalanceAccumulator_kW;
        if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            annualBalanceAccumulator_kW = annualElectricityBalanceAccumulator_kW;
        } else {
            annualBalanceAccumulator_kW = annualHeatBalanceAccumulator_kW;
        }

        double[] balance_kW = annualBalanceAccumulator_kW.getTimeSeries_kW();
        // index with peak import
        int maximumIndex = LUXMath.indexOfMaximum(balance_kW);

        double peakTime_h = maximumIndex * timeParameters.getTimeStep_h();
        double duration_h = annualBalanceAccumulator_kW.getDuration();
        double accumulatorStartTime_h = RapidRunData.getPeakWindowStart_h(peakTime_h, 7 * 24, duration_h);
        DataSet dataSet =
                annualBalanceAccumulator_kW.getDataSet(
                        timeParameters.getRunStartTime_h(),
                        accumulatorStartTime_h,
                        accumulatorStartTime_h + 24 * 7
        );

        return dataSet;
    }

    public DataSet getPeakExportWeekDataSet(TimeParameters timeParameters) {
        Accumulator annualBalanceAccumulator_kW;
        if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            annualBalanceAccumulator_kW = annualElectricityBalanceAccumulator_kW;
        } else {
            annualBalanceAccumulator_kW = annualHeatBalanceAccumulator_kW;
        }

        double[] balance_kW = annualBalanceAccumulator_kW.getTimeSeries_kW();
        // index with peak export
        int minimumIndex = LUXMath.indexOfMinimum(balance_kW);

        double peakTime_h = minimumIndex * timeParameters.getTimeStep_h();
        double duration_h = annualBalanceAccumulator_kW.getDuration();
        double accumulatorStartTime_h = RapidRunData.getPeakWindowStart_h(peakTime_h, 7 * 24, duration_h);
        DataSet dataSet =
                annualBalanceAccumulator_kW.getDataSet(
                        timeParameters.getRunStartTime_h(),
                        accumulatorStartTime_h,
                        accumulatorStartTime_h + 24 * 7
        );

        return dataSet;
    }

    void getCurrentChargingInformation(TimeParameters timeParameters) {
        currentChargingPowerBalancingThisGridNode_kW = 0;
        currentNumberOfChargeRequestsBalancingThisGridNode = 0;

        for (GridConnection GC : connectedGridConnections) {
            if (GC.getChargingManagement() instanceof ChargingManagementGridBalancing) {
                for (EAElectricVehicle electricVehicle : GC.electricVehicles) {
                    currentChargingPowerBalancingThisGridNode_kW += electricVehicle.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY);
                }
                for (EAChargingSession chargingSession : GC.chargingSessions) {
                    currentChargingPowerBalancingThisGridNode_kW += chargingSession.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY);
                }
                currentNumberOfChargeRequestsBalancingThisGridNode += GC
                    .getChargePoint()
                    .getCurrentNumberOfChargeRequests();
            }
        }
        // Low pass filter
        double filterTimeScale_h = 5 * 24;
        double filterDifferenceGain_r = 1 / (filterTimeScale_h / timeParameters.getTimeStep_h());
        lowPassedLoadFilter_kW += (currentLoad_kW - currentChargingPowerBalancingThisGridNode_kW - lowPassedLoadFilter_kW) * filterDifferenceGain_r;
        // lowPassedLoadFilter_kW += (currentLoad_kW - lowPassedLoadFilter_kW) * filterDifferenceGain_r;
    }

    public int getCurrentNumberOfChargeRequestsBalancingThisGridNode() {
        return currentNumberOfChargeRequestsBalancingThisGridNode;
    }

    public double getCurrentChargingPowerBalancingThisGridNode_kW() {
        return currentChargingPowerBalancingThisGridNode_kW;
    }

    public double calculateHeatNodeTransportLoss_kW(double latitudeConnectedGN, double longitudeConnectedGN) {
        double totalDistance_m =
                GISUtil.calculateManhattanDistance_m(latitude, longitude, latitudeConnectedGN, longitudeConnectedGN);
        double heatLoss_kW = totalDistance_m * heatLossFactorTransport_kWpm;

        return heatLoss_kW;
    }

    void sumLoads() {
        currentLoad_kW = 0;
        currentLoss_kW = 0;
        // determine the net energy flows from all subconnections by nodetype
        for (GridNode connectedGN : connectedGridNodes) {
            currentLoad_kW += connectedGN.currentLoad_kW;
            if (energyCarrier == OL_EnergyCarriers.HEAT
                    && parentNodeID != null
                    && (!connectedGN.connectedGridConnections.isEmpty() || connectedGN.currentLoad_kW != 0)) {
                double heatLoss_kW = 0;
                heatLoss_kW = calculateHeatNodeTransportLoss_kW(connectedGN.latitude, connectedGN.longitude);
                currentLoad_kW += heatLoss_kW;
                currentLoss_kW += heatLoss_kW;
            }
        }

        for (GridConnection GC : connectedGridConnections) {
            currentLoad_kW += GC.currentBalanceFlowsMap_kW.get(energyCarrier);
            if (energyCarrier == OL_EnergyCarriers.HEAT && parentNodeID != null) {
                double heatLoss_kW = heatLossFactorDistribution_kW;
                currentLoad_kW += heatLoss_kW;
                currentLoss_kW += heatLoss_kW;
            }
        }
    }
}
