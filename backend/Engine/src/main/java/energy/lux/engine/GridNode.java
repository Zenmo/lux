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
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargingManagementGridBalancing;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.GISUtil;
import java.awt.Color;
import java.lang.reflect.*;
import java.util.*;

public class GridNode extends Agent {
    public EnergyModel energyModel;
    public ZLink connections = new ZLink();
    public DataSet data_liveLoad_kW;
    public DataSet data_liveCapacitySupply_kW;
    public DataSet data_liveCapacityDemand_kW;
    public DataSet data_totalLoad_kW;
    public DataSet data_summerWeekLoad_kW;
    public DataSet data_winterWeekLoad_kW;
    public boolean v_congested = false;
    public String v_congestionMode = "No congestion atm";
    public double v_peakLoadAbsolute_kW = 0;
    public double v_loadFactor_fr = 0;
    public double v_averageAbsoluteLoadElectricity_kW = 0;
    public double v_timeOfPeakPosLoadFiltered_h;
    public double v_currentLoadElectricityLowPassed_kW = 0;
    public double v_lowPassFactor_fr =
            min(
            // min(1, 0.8 * energyModel.p_timeStep_h), is there an initialisation function
    1,
            0.8 * 0.25);
    public double v_peakLoadFilteredElectricity_kW = 0;
    public double v_timeOfPeakLoadFiltered_h;
    public double v_peakPosLoadElectricity_kW = 0;
    public double v_peakNegLoadElectricity_kW = 0;
    public double v_timeOfPeakNegLoadFiltered_h;
    public double v_currentCongestionPrice_eurpkWh;
    public double v_filteredLoadCongestionPricing_kW;
    public double // min(1, 0.25 * energyModel.p_timeStep_h), is there an initialisation
    // min(1, 0.25 * energyModel.p_timeStep_h), is there an initialisation
    v_lowPassFactorCongestionPricing_fr = min(1, 0.25 * 0.25);
    public double v_totalTimeOverloaded_h = 0;
    public double v_annualExcessImport_MWh = 0;
    public double v_annualExcessExport_MWh = 0;
    public double v_summerWeekExcessImport_MWh = 0;
    public double v_summerWeekExcessExport_MWh = 0;
    public double v_winterWeekExcessImport_MWh = 0;
    public double v_winterWeekExcessExport_MWh = 0;
    public double v_daytimeExcessImport_MWh = 0;
    public double v_daytimeExcessExport_MWh = 0;
    public double v_nighttimeExcessImport_MWh = 0;
    public double v_nighttimeExcessExport_MWh = 0;
    public double v_weekdayExcessImport_MWh = 0;
    public double v_weekdayExcessExport_MWh = 0;
    public double v_weekendExcessImport_MWh = 0;
    public double v_weekendExcessExport_MWh = 0;
    public ZeroAccumulator acc_annualElectricityBalance_kW;
    public double v_currentLocalNodalPrice_eurpkWh;
    public double v_currentTotalNodalPrice_eurpkWh;
    public double v_currentParentNodalPrice_eurpkWh = 0.1;
    public double v_totalInstalledWindPower_kW = 0;
    public double v_totalInstalledPVPower_kW = 0;
    public double v_electricityYieldForecast_fr = 0.0;
    // PHASE2: was `= new ZeroAccumulator(true, energyModel.p_timeStep_h, 8760)` — an eager field
    // initializer
    // that dereferences the container link `energyModel` during `new GridNode()`, before the loader
    // sets it
    // (AnyLogic injects the container link before field inits; the headless port cannot). acc_DLR_kW
    // is DEAD
    // (only a commented-out usage at line ~278; DLR/dynamic-line-rating is disabled), so declare it
    // lazily
    // like the sibling acc_annualElectricityBalance_kW (line 123). Faithful: never read in the active
    // calc.
    public ZeroAccumulator acc_DLR_kW;
    public double v_currentDLRCapacity_kW = 0;
    public double v_currentLoad_kW;
    public double v_totalImport_MWh;
    public double v_totalExport_MWh;
    public double v_summerWeekImport_MWh;
    public double v_summerWeekExport_MWh;
    public double v_winterWeekImport_MWh;
    public double v_winterWeekExport_MWh;
    public double v_daytimeImport_MWh = 0;
    public double v_daytimeExport_MWh = 0;
    public double v_weekdayImport_MWh = 0;
    public double v_weekdayExport_MWh = 0;
    public double v_nighttimeImport_MWh = 0;
    public double v_nighttimeExport_MWh = 0;
    public double v_weekendImport_MWh = 0;
    public double v_weekendExport_MWh = 0;
    public double v_currentChargingPowerBalancingThisGN_kW = 0;
    public int v_currentNumberOfChargeRequestsBalancingThisGN = 0;
    public double v_nextNumberOfChargingChargePoints;
    public double v_lowPassedLoadFilter_kW = 0;
    public ZeroAccumulator acc_annualHeatBalance_kW;
    public double v_currentLoss_kW = 0;
    public String p_gridNodeID;
    public String p_parentNodeID;
    public OL_GridNodeType p_nodeType;
    public OL_EnergyCarriers p_energyCarrier;
    public double p_capacity_kW;
    public J_EAStorageHeat p_transportBuffer;
    public GridOperator p_ownerGridOperator;
    public String p_gridNodeOwnerID;
    public boolean b_transportBufferValid;
    public double p_longitude;
    public double p_latitude;
    public GIS_Object gisObject;
    public String p_serviceAreaGisRegionString;
    public String p_description;
    public boolean p_realCapacityAvailable;
    public Color p_uniqueColor;
    public double p_localNodalPricingFactor_eurpkWh;
    public Color p_defaultLineColor;
    public Color p_defaultFillColor;
    public double p_localNodalPricingTreshold_fr;
    public double p_originalCapacity_kW;
    public OL_GridNodeProfileLoaderType p_profileType = OL_GridNodeProfileLoaderType.NO_PROFILE;
    // PHASE2B port-gap fix: AnyLogic GridNode param p_profileType defaults to NO_PROFILE
    // (GridNode/Variables.xml). The extractor dropped the default -> null. Load-bearing: the demand
    // creators gate their electricity attach on `gridNodeProfileLoaderType == NO_PROFILE`; a null
    // here
    // (demo nodes carry no profile data) would silently suppress ALL company/house electricity
    // demand.
    public double p_heatLossFactorDistribution_kW;
    public double p_heatLossFactorTransport_kWpm;
    public ArrayList<GridConnection> c_connectedGridConnections = new ArrayList<>();
    public ArrayList<EnergyCoop> c_energyCoops = new ArrayList<>();
    public ArrayList<GridNode> c_connectedGridNodes = new ArrayList<>();

    // ---- AdditionalClassCode ----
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

    // ---- Functions ----
    void f_connectToParentNode() {
        GridNode myParentNode = findFirst(energyModel.pop_gridNodes, p -> p.p_gridNodeID.equals(p_parentNodeID));
        if (myParentNode instanceof GridNode) {
            // superConnection.connectTo(myParentNode);
            myParentNode.f_connectToChild(this);
        }

        GridOperator myParentGridOperator =
                findFirst(energyModel.pop_gridOperators, p -> p.p_actorID.equals(p_gridNodeOwnerID));
        if (myParentGridOperator instanceof GridOperator) {
            p_ownerGridOperator = myParentGridOperator;
            // superConnection.connectTo(myParentGridOperator);
            myParentGridOperator.f_connectToChild(this, p_energyCarrier);
        }
    }

    public void f_connectToChild(Agent ConnectingChildNode) {
        // subConnections.connectTo(ConnectingChildNode);
        if (ConnectingChildNode instanceof GridNode) {
            c_connectedGridNodes.add((GridNode) ConnectingChildNode);
        }

        if (ConnectingChildNode instanceof GridConnection) {
            c_connectedGridConnections.add((GridConnection) ConnectingChildNode);
        }

        if (ConnectingChildNode instanceof EnergyCoop) {
            c_energyCoops.add((EnergyCoop) ConnectingChildNode);
        }
        /*if( ConnectingChildNode instanceof EnergyAsset ) {
    	J_EA j_ea = (J_EA) ConnectingChildNode;
    	c_connectedEnergyAssets.add(j_ea);
    	if (j_ea instanceof J_EAConsumption) {
    		c_connectedConsumptionAssets.add((J_EAConsumption)j_ea);
    	} else if (j_ea instanceof J_EAProduction ) {
    		c_connectedProductionAssets.add((J_EAProduction)j_ea);
    	} else if (j_ea instanceof J_EAStorage ) {
    		c_connectedStorageAssets.add((J_EAStorage)j_ea);
    		if (j_ea instanceof J_EAStorageHeat) {
    			p_transportBuffer = (J_EAStorageHeat)j_ea;
    		}
    	} else if (j_ea instanceof J_EAConversion) {
    		c_connectedConversionAssets.add((J_EAConversion)j_ea);
    //	if (EA.j_ea instanceof J_EAConversionGasBurner || EA.j_ea instanceof J_EAConversionHeatPump || EA.j_ea instanceof J_EAConversionHeatDeliverySet ) {
    	//	p_HeatingAsset = EA;
    //		//traceln("heatingAsset class " + p_spaceHeatingAsset.getClass().toString());
    //	}
    	} else {
    		traceln("f_connectToChild in EnergyAsset: Exception! EnergyAsset " + ConnectingChildNode.getId() + " is of unknown type or null! ");
    	}
    }*/
    }

    void f_nodeMetering(J_TimeVariables timeVariables, J_TimeParameters timeParameters, boolean isRapidRun) {
        // v_averageAbsoluteLoadElectricity_kW = ( v_electricityDrawn_kWh + v_electricityDelivered_kWh )
        // / energyModel.t_h;
        // v_loadFactor_fr = v_averageAbsoluteLoadElectricity_kW /
        // abs(v_peakLoadAbsoluteElectricity_kW);
        if (isRapidRun) {
            /*if (energyModel.b_enableDLR) {
      	acc_annualElectricityBalance_kW.addStep(100*v_currentLoadElectricity_kW/ (p_capacity_kW * energyModel.v_currentDLRfactor_fr));
      	//acc_DLR_kW.addStep( p_capacity_kW * energyModel.v_currentDLRfactor_fr);
      } else {
      	acc_annualElectricityBalance_kW.addStep(v_currentLoadElectricity_kW;
      }*/
            if (((Double) v_currentLoad_kW).isNaN()) {
                traceln("v_currentLoad_kW is NaN! On GridNode %s, time %s h", this, timeVariables.getT_h());
                pauseSimulation();
            }

            if (p_energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                acc_annualElectricityBalance_kW.addStep(v_currentLoad_kW);
            } else if (p_energyCarrier == OL_EnergyCarriers.HEAT) {
                acc_annualHeatBalance_kW.addStep(v_currentLoad_kW);
            }

            double currentImport_MWh = max(0, v_currentLoad_kW) * timeParameters.getTimeStep_h() / 1000;
            double currentExport_MWh = max(0, -v_currentLoad_kW) * timeParameters.getTimeStep_h() / 1000;
            double currentExcessImport_MWh =
                    max(0, v_currentLoad_kW - p_capacity_kW) * timeParameters.getTimeStep_h() / 1000;
            double currentExcessExport_MWh =
                    max(0, -v_currentLoad_kW - p_capacity_kW) * timeParameters.getTimeStep_h() / 1000;

            v_totalImport_MWh += currentImport_MWh;
            v_totalExport_MWh += currentExport_MWh;
            v_annualExcessImport_MWh += currentExcessImport_MWh;
            v_annualExcessExport_MWh += currentExcessExport_MWh;
            // Year
            if (timeVariables.getT_h() % 1 == 0) {
                data_totalLoad_kW.add(timeVariables.getT_h(), v_currentLoad_kW);
            }
            // SummerWeek
            if (timeVariables.isSummerWeek()) {
                v_summerWeekImport_MWh += currentImport_MWh;
                v_summerWeekExport_MWh += currentExport_MWh;
                v_summerWeekExcessImport_MWh += currentExcessImport_MWh;
                v_summerWeekExcessExport_MWh += currentExcessExport_MWh;

                data_summerWeekLoad_kW.add(timeVariables.getAnyLogicTime_h(), v_currentLoad_kW);
            }
            // Winterweek
            if (timeVariables.isWinterWeek()) {
                v_winterWeekImport_MWh += currentImport_MWh;
                v_winterWeekExport_MWh += currentExport_MWh;
                v_winterWeekExcessImport_MWh += currentExcessImport_MWh;
                v_winterWeekExcessExport_MWh += currentExcessExport_MWh;

                data_winterWeekLoad_kW.add(timeVariables.getAnyLogicTime_h(), v_currentLoad_kW);
            }
            // Daytime
            if (timeVariables.isDaytime()) {
                v_daytimeImport_MWh += currentImport_MWh;
                v_daytimeExport_MWh += currentExport_MWh;
                v_daytimeExcessImport_MWh += currentExcessImport_MWh;
                v_daytimeExcessExport_MWh += currentExcessExport_MWh;
            }
            // Weekdays
            if (timeVariables.isWeekday()) {
                // Simulation starts on a Thursday, hence the +3 day offset on t_h
                v_weekdayImport_MWh += currentImport_MWh;
                v_weekdayExport_MWh += currentExport_MWh;
                v_weekdayExcessImport_MWh += currentExcessImport_MWh;
                v_weekdayExcessExport_MWh += currentExcessExport_MWh;
            }
        } else {
            data_liveCapacitySupply_kW.add(timeVariables.getT_h(), -p_capacity_kW);
            data_liveCapacityDemand_kW.add(timeVariables.getT_h(), p_capacity_kW);
            data_liveLoad_kW.add(timeVariables.getT_h(), v_currentLoad_kW);
        }
    }

    public void f_setCongestionTariff(double price_eurpkWh) {
        for (GridConnection gc : c_connectedGridConnections) {
            // traceln("Gc "+ gc.toString() + ", price "+ price_eurpkWh + ", allowance "+ allowance_kW
            // +".");
            gc.p_owner.v_currentNodalPrice_eurpkWh = price_eurpkWh;
        }
        for (EnergyCoop e : c_energyCoops) {
            e.v_currentNodalPrice_eurpkWh = price_eurpkWh;
        }
    }

    void f_calculateEnergyBalance(J_TimeVariables timeVariables, J_TimeParameters timeParameters, boolean isRapidRun) {
        f_sumLoads();
        // Low-pass filtered grid load
        // double lowPassFraction = min(1,1*1.2*energyModel.p_timeStep_h); // smaller value results in
        // more filtering
        if (p_energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            v_currentLoadElectricityLowPassed_kW += v_lowPassFactor_fr * (v_currentLoad_kW - v_currentLoadElectricityLowPassed_kW);
            v_filteredLoadCongestionPricing_kW += v_lowPassFactorCongestionPricing_fr * (v_currentLoad_kW - v_filteredLoadCongestionPricing_kW);
            // v_currentLocalNodalPrice_eurpkWh = v_filteredLoadCongestionPricing_kW / p_capacity_kW *
            // p_localNodalPricingFactor_eurpkWh;
            v_currentDLRCapacity_kW = energyModel.v_currentDLRfactor_fr * p_capacity_kW;
            v_currentLocalNodalPrice_eurpkWh = signum(v_filteredLoadCongestionPricing_kW) * max(
                    0,
                    abs(v_filteredLoadCongestionPricing_kW) - v_currentDLRCapacity_kW * p_localNodalPricingTreshold_fr
            ) / ((1 - p_localNodalPricingTreshold_fr) * v_currentDLRCapacity_kW) * p_localNodalPricingFactor_eurpkWh;
        }
        // v_currentLocalNodalPrice_eurpkWh = (abs(v_filteredLoadCongestionPricing_kW /
        // currentNodeCapacity_kW) - p_localNodalPricingTreshold_fr) /
        // (1-p_localNodalPricingTreshold_fr) * p_localNodalPricingFactor_eurpkWh;
        if (isRapidRun) {
            if (p_energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                if (abs(v_currentLoadElectricityLowPassed_kW) > p_capacity_kW) {
                    // traceln("Overloaded gridNode %s! %s kW", p_gridNodeID,
                    // abs(v_currentLoadElectricityLowPassed_kW));
                    v_totalTimeOverloaded_h += timeParameters.getTimeStep_h();
                }
                if (abs(v_currentLoadElectricityLowPassed_kW) > abs(v_peakLoadFilteredElectricity_kW)) {
                    // store maximum absolute load, but retain
                    // sign!
                    v_peakLoadFilteredElectricity_kW = (v_currentLoadElectricityLowPassed_kW);
                    v_timeOfPeakLoadFiltered_h = timeVariables.getT_h();
                }
                if (v_currentLoadElectricityLowPassed_kW < v_peakNegLoadElectricity_kW) {
                    // store peak negative load and time
                    v_peakNegLoadElectricity_kW = v_currentLoadElectricityLowPassed_kW;
                    v_timeOfPeakNegLoadFiltered_h = timeVariables.getT_h();
                }
                if (v_currentLoadElectricityLowPassed_kW > v_peakPosLoadElectricity_kW) {
                    // store peak positive load and time
                    v_peakPosLoadElectricity_kW = v_currentLoadElectricityLowPassed_kW;
                    v_timeOfPeakPosLoadFiltered_h = timeVariables.getT_h();
                }
            }

            if (abs(v_currentLoad_kW) > abs(v_peakLoadAbsolute_kW)) {
                // store maximum absolute load, but retain sign!
                v_peakLoadAbsolute_kW = v_currentLoad_kW;
                // v_timeOfPeakLoad_h = energyModel.t_h;
            }
        } else {
            data_liveLoad_kW.update();
            data_liveCapacityDemand_kW.update();
            data_liveCapacitySupply_kW.update();
        }
        /*
    if (p_energyType.equals(OL_EnergyCarriers.HEAT) & b_transportBufferValid ) { // Thermal load unbalance goes into transportBuffer
    //	double v_powerFraction_fr = Double.isNaN( -v_currentLoadHeat_kW / p_transportBuffer.getHeatCapacity_kW() )? 0 : -v_currentLoadHeat_kW / p_transportBuffer.getHeatCapacity_kW();
    	//traceln("GridNode Heat v_currentLoadHeat_kW: %s", v_currentLoadHeat_kW);
    	double v_powerFraction_fr = -v_currentLoadHeat_kW / p_transportBuffer.getHeatCapacity_kW();

    	//p_transportBuffer.operate(v_powerFraction_fr);
    	//traceln("DistrictHeating network heatcapacity = "+ p_transportBuffer.getHeatCapacity_kW()+" kW, water temperature " + p_transportBuffer.getCurrentTemperature() + " deg C, buffer power fraction " + v_powerFraction_fr * 100 + " %, transportbuffer HeatCapacity_kW " + p_transportBuffer.getHeatCapacity_kW());
    	p_transportBuffer.f_updateAllFlows(v_powerFraction_fr);
    	//traceln("DistrictHeating Grid temperature: %s degC", p_transportBuffer.getCurrentTemperature());
    	//traceln("DistrictHeating network water temperature " + p_transportBuffer.getCurrentTemperature() + " deg C, buffer power fraction " + v_powerFraction_fr * 100 + " %, transportbuffer HeatCapacity_kW " + p_transportBuffer.getHeatCapacity_kW());
    } else if(abs(v_currentLoadHeat_kW)>0.001) {
    	traceln("Non-zero heat-load on district heating network without valid transport buffer!");
    }
    */
        // traceln("GridNode " + p_gridNodeID + " update at time " + time(HOUR));
        f_nodeMetering(timeVariables, timeParameters, isRapidRun);

        f_getCurrentChargingInformation(timeParameters);
    }

    void f_resetStates(J_TimeParameters timeParameters) {
        // Current status
        v_currentLoad_kW = 0;
        v_currentLoadElectricityLowPassed_kW = 0;
        v_currentDLRCapacity_kW = p_capacity_kW;
        v_congested = false;
        v_currentCongestionPrice_eurpkWh = 0;
        v_filteredLoadCongestionPricing_kW = 0;
        // Performance variables
        v_peakLoadAbsolute_kW = 0;
        // v_averageAbsoluteLoadElectricity_kW = 0;
        // v_loadFactor_fr = 0;
        v_timeOfPeakLoadFiltered_h = 0;
        v_timeOfPeakNegLoadFiltered_h = 0;
        v_timeOfPeakPosLoadFiltered_h = 0;
        v_peakPosLoadElectricity_kW = 0;
        v_peakNegLoadElectricity_kW = 0;
        v_peakLoadFilteredElectricity_kW = 0;
        v_timeOfPeakLoadFiltered_h = 0;
        v_totalTimeOverloaded_h = 0;

        v_totalImport_MWh = 0;
        v_totalExport_MWh = 0;
        v_annualExcessImport_MWh = 0;
        v_annualExcessExport_MWh = 0;

        v_summerWeekImport_MWh = 0;
        v_summerWeekExport_MWh = 0;
        v_summerWeekExcessImport_MWh = 0;
        v_summerWeekExcessExport_MWh = 0;

        v_winterWeekImport_MWh = 0;
        v_winterWeekExport_MWh = 0;
        v_winterWeekExcessImport_MWh = 0;
        v_winterWeekExcessExport_MWh = 0;

        v_daytimeImport_MWh = 0;
        v_daytimeExport_MWh = 0;
        v_daytimeExcessImport_MWh = 0;
        v_daytimeExcessExport_MWh = 0;

        v_nighttimeImport_MWh = 0;
        v_nighttimeExport_MWh = 0;
        v_nighttimeExcessImport_MWh = 0;
        v_nighttimeExcessExport_MWh = 0;

        v_weekdayImport_MWh = 0;
        v_weekdayExport_MWh = 0;
        v_weekdayExcessImport_MWh = 0;
        v_weekdayExcessExport_MWh = 0;

        v_weekendImport_MWh = 0;
        v_weekendExport_MWh = 0;
        v_weekendExcessImport_MWh = 0;
        v_weekendExcessExport_MWh = 0;
        // Reset Accumulators
        acc_annualElectricityBalance_kW = new ZeroAccumulator(
                true,
                timeParameters.getTimeStep_h(),
                timeParameters.getRunEndTime_h() - timeParameters.getRunStartTime_h()
        );
        acc_annualHeatBalance_kW = new ZeroAccumulator(
                true,
                timeParameters.getTimeStep_h(),
                timeParameters.getRunEndTime_h() - timeParameters.getRunStartTime_h()
        );
        // acc_annualElectricityBalance_kW.reset();
    }

    void f_calculateKPIs() {
        // Calcs nighttime
        v_nighttimeImport_MWh = v_totalImport_MWh - v_daytimeExcessImport_MWh;
        v_nighttimeExport_MWh = v_totalExport_MWh - v_daytimeExcessExport_MWh;
        v_nighttimeExcessImport_MWh = v_annualExcessImport_MWh - v_daytimeExcessImport_MWh;
        v_nighttimeExcessExport_MWh = v_annualExcessExport_MWh - v_daytimeExcessExport_MWh;
        // Calcs weekend
        v_weekendImport_MWh = v_totalImport_MWh - v_weekdayImport_MWh;
        v_weekendExport_MWh = v_totalExport_MWh - v_weekdayExport_MWh;
        v_weekendExcessImport_MWh = v_annualExcessImport_MWh - v_weekdayExcessImport_MWh;
        v_weekendExcessExport_MWh = v_annualExcessExport_MWh - v_weekdayExcessExport_MWh;
    }

    public ArrayList<GridNode> f_getConnectedGridNodes() {
        return this.c_connectedGridNodes;
    }

    public ArrayList<GridConnection> f_getConnectedGridConnections() {
        return this.c_connectedGridConnections;
    }

    void f_propagateNodalPricing() {
        v_currentTotalNodalPrice_eurpkWh = v_currentParentNodalPrice_eurpkWh + v_currentLocalNodalPrice_eurpkWh;
        for (GridNode GN : c_connectedGridNodes) {
            GN.v_currentParentNodalPrice_eurpkWh = v_currentTotalNodalPrice_eurpkWh;
        }
    }

    void f_initializeGridnode() {
        // PHASE2 port-gap fix: the six live-mode chart DataSets (data_liveLoad_kW/…/data_totalLoad_kW/
        // data_summerWeekLoad_kW/data_winterWeekLoad_kW, declared at fields 60-65) are chart datasets
        // AnyLogic
        // auto-creates from Level.level.xml; the extractor left them null. f_nodeMetering writes
        // data_totalLoad_kW
        // (hourly) and the week sets UNCONDITIONALLY (no rapid-run guard, unlike
        // GC.f_connectionMetering), so they
        // must be non-null. They are live-UI only — NOT part of the rapid-run results (J_RapidRunData)
        // — so the
        // ring-buffer capacity is not result-affecting. Sized to hold a year/week without wrapping.
        if (data_totalLoad_kW == null) {
            data_totalLoad_kW = new DataSet(8760);
            data_summerWeekLoad_kW = new DataSet(700);
            data_winterWeekLoad_kW = new DataSet(700);
            data_liveLoad_kW = new DataSet(200);
            data_liveCapacitySupply_kW = new DataSet(200);
            data_liveCapacityDemand_kW = new DataSet(200);
        }
        v_totalInstalledWindPower_kW = 0;
        v_totalInstalledPVPower_kW = 0;

        for (GridConnection GC : c_connectedGridConnections) {
            if (GC.v_isActive) {
                v_totalInstalledWindPower_kW += GC.v_liveAssetsMetaData.totalInstalledWindPower_kW;
                v_totalInstalledPVPower_kW += GC.v_liveAssetsMetaData.totalInstalledPVPower_kW;
            }
        }

        for (GridNode GN : c_connectedGridNodes) {
            v_totalInstalledWindPower_kW += GN.v_totalInstalledWindPower_kW;
            v_totalInstalledPVPower_kW += GN.v_totalInstalledPVPower_kW;
        }
        /*
    if ( p_energyType == OL_EnergyCarriers.HEAT ) {
    	double capacityHeat_kW = 1000000;
    	double lossFactor_WpK = 10000;
    	double heatCapacity_JpK = 10000 * 3.6e6;
    	double InitialStateOfCharge_degC = 60;
    	double soilTemperature_degC = energyModel.p_undergroundTemperature_degC;
    	p_transportBuffer = new J_EAStorageHeat(null, OL_EAStorageTypes.HEATBUFFER, capacityHeat_kW, lossFactor_WpK, energyModel.p_timeStep_h, InitialStateOfCharge_degC, 10.0, 90.0, InitialStateOfCharge_degC, heatCapacity_JpK, "AIR" );
    	p_transportBuffer.updateAmbientTemperature(soilTemperature_degC);
    	b_transportBufferValid = true;
    	energyModel.c_energyAssets.add(p_transportBuffer);
    	energyModel.c_storageAssets.add(p_transportBuffer);
    }*/
    }

    void f_updateForecasts() {
        // The ElectricityYieldForecast assumes solar and wind forecasts have the same forecast time
        if (v_totalInstalledPVPower_kW + v_totalInstalledWindPower_kW > 0) {
            v_electricityYieldForecast_fr = (energyModel.pf_PVProduction35DegSouth_fr.getForecast() * v_totalInstalledPVPower_kW
                    + energyModel.pf_windProduction_fr.getForecast() * v_totalInstalledWindPower_kW) / (v_totalInstalledPVPower_kW
                    + v_totalInstalledWindPower_kW);
        }
    }

    public void f_updateTotalInstalledProductionAssets(OL_EnergyAssetType energyAssetType, double power_kw, boolean increase) {
        if (energyAssetType == OL_EnergyAssetType.WINDMILL) {
            if (increase) {
                v_totalInstalledWindPower_kW += power_kw;
            } else {
                v_totalInstalledWindPower_kW -= power_kw;
            }
        } else if (energyAssetType == OL_EnergyAssetType.PHOTOVOLTAIC) {
            if (increase) {
                v_totalInstalledPVPower_kW += power_kw;
            } else {
                v_totalInstalledPVPower_kW -= power_kw;
            }
        } else {
            throw new IllegalStateException("Wrong energy asset type");
        }

        if (p_parentNodeID != null) {
            GridNode myParentNode = findFirst(energyModel.pop_gridNodes, p -> p.p_gridNodeID.equals(p_parentNodeID));
            if (myParentNode != null) {
                myParentNode.f_updateTotalInstalledProductionAssets(energyAssetType, power_kw, increase);
            }
        }
    }

    public List<GridNode> f_getLowerLVLConnectedGridNodes() {
        List<GridNode> allConnectedGridNodes = new ArrayList<GridNode>();

        for (GridNode GN : c_connectedGridNodes) {
            allConnectedGridNodes.addAll(GN.f_getAllConnectedGridNodes_recursion(new ArrayList<GridNode>()));
        }

        return allConnectedGridNodes;
    }

    List<GridNode> f_getAllConnectedGridNodes_recursion(List<GridNode> allConnectedGridNodes) {
        // Add to collection
        allConnectedGridNodes.add(this);
        // Recursive loop (repeat this function till bottom)
        if (c_connectedGridNodes.size() == 0) {
            return allConnectedGridNodes;
        } else {
            for (GridNode GN : c_connectedGridNodes) {
                GN.f_getAllConnectedGridNodes_recursion(allConnectedGridNodes);
                // allConnectedGridNodes.addAll(GN.f_getAllConnectedGridNodes(allConnectedGridNodes));
            }
            return allConnectedGridNodes;
        }
    }

    public ArrayList<GridConnection> f_getAllLowerLVLConnectedGridConnections() {
        ArrayList<GridConnection> AllLowerLVLConnectedGridConnections = new ArrayList<GridConnection>();

        for (GridNode GN : f_getLowerLVLConnectedGridNodes()) {
            AllLowerLVLConnectedGridConnections.addAll(GN.f_getConnectedGridConnections());
        }

        AllLowerLVLConnectedGridConnections.addAll(this.c_connectedGridConnections);

        return AllLowerLVLConnectedGridConnections;
    }

    public J_LoadDurationCurves f_getDuurkrommes(J_TimeParameters timeParameters) {
        return new J_LoadDurationCurves(acc_annualElectricityBalance_kW.getTimeSeries_kW(), timeParameters);
    }

    /** The carrier this node keeps its balance in: heat for a heat network node, electricity for every other node. */
    public OL_EnergyCarriers f_getBalanceCarrier() {
        return p_energyCarrier == OL_EnergyCarriers.HEAT ? OL_EnergyCarriers.HEAT : OL_EnergyCarriers.ELECTRICITY;
    }

    /**
     * The node's own balance over the year, in its own carrier: what it takes counts positive, what it feeds in
     * negative. Null before the first year run.
     */
    public ZeroAccumulator f_getBalanceAccumulator_kW() {
        return p_energyCarrier == OL_EnergyCarriers.HEAT ? acc_annualHeatBalance_kW : acc_annualElectricityBalance_kW;
    }

    /**
     * Like {@link #f_getDuurkrommes}, but made from the balance in the node's own carrier. Null before the first year
     * run.
     */
    public J_LoadDurationCurves f_getBalanceLoadDurationCurves(J_TimeParameters timeParameters) {
        ZeroAccumulator balance_kW = f_getBalanceAccumulator_kW();
        return balance_kW != null ? new J_LoadDurationCurves(balance_kW.getTimeSeries_kW(), timeParameters) : null;
    }

    /** The most the node took in one moment of the year, never below zero. Unknown before the first year run. */
    public double f_getPeakDelivery_kW() {
        ZeroAccumulator balance_kW = f_getBalanceAccumulator_kW();
        return balance_kW != null ? max(0.0, balance_kW.getMaxPower_kW()) : Double.NaN;
    }

    /**
     * The most the node fed in at one moment of the year, as a positive number and never below zero. Unknown before
     * the first year run.
     */
    public double f_getPeakFeedin_kW() {
        ZeroAccumulator balance_kW = f_getBalanceAccumulator_kW();
        return balance_kW != null ? max(0.0, -balance_kW.getMinPower_kW()) : Double.NaN;
    }

    public DataSet f_getPeakImportWeekDataSet(J_TimeParameters timeParameters) {
        ZeroAccumulator acc_annualBalance_kW;
        if (p_energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            acc_annualBalance_kW = acc_annualElectricityBalance_kW;
        } else {
            acc_annualBalance_kW = acc_annualHeatBalance_kW;
        }

        double[] balance_kW = acc_annualBalance_kW.getTimeSeries_kW();
        // index with peak import
        Integer maxIndex = 0;
        for (int i = 1; i < balance_kW.length; i++) {
            if (balance_kW[i] > balance_kW[maxIndex]) {
                maxIndex = i;
            }
        }

        double peakTime_h = maxIndex * timeParameters.getTimeStep_h();
        double duration_h = acc_annualBalance_kW.getDuration();
        double accStartTime_h = min(duration_h - 7 * 24, max(0, peakTime_h - 3.5 * 24));
        DataSet ds =
                acc_annualBalance_kW.getDataSet(
                        timeParameters.getRunStartTime_h(),
                        accStartTime_h,
                        accStartTime_h + 24 * 7
        );

        return ds;
    }

    public DataSet f_getPeakExportWeekDataSet(J_TimeParameters timeParameters) {
        ZeroAccumulator acc_annualBalance_kW;
        if (p_energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            acc_annualBalance_kW = acc_annualElectricityBalance_kW;
        } else {
            acc_annualBalance_kW = acc_annualHeatBalance_kW;
        }

        double[] balance_kW = acc_annualBalance_kW.getTimeSeries_kW();
        // index with peak import
        Integer minIndex = 0;
        for (int i = 1; i < balance_kW.length; i++) {
            if (balance_kW[i] < balance_kW[minIndex]) {
                minIndex = i;
            }
        }

        double peakTime_h = minIndex * timeParameters.getTimeStep_h();
        double duration_h = acc_annualBalance_kW.getDuration();
        double accStartTime_h = min(duration_h - 7 * 24, max(0, peakTime_h - 3.5 * 24));
        DataSet ds =
                acc_annualBalance_kW.getDataSet(
                        timeParameters.getRunStartTime_h(),
                        accStartTime_h,
                        accStartTime_h + 24 * 7
        );

        return ds;
    }

    void f_getCurrentChargingInformation(J_TimeParameters timeParameters) {
        v_currentChargingPowerBalancingThisGN_kW = 0;
        v_currentNumberOfChargeRequestsBalancingThisGN = 0;

        for (GridConnection GC : c_connectedGridConnections) {
            if (GC.f_getChargingManagement() instanceof J_ChargingManagementGridBalancing) {
                for (J_EAEV ev : GC.c_electricVehicles) {
                    v_currentChargingPowerBalancingThisGN_kW += ev.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY);
                }
                for (J_EAChargingSession cs : GC.c_chargingSessions) {
                    v_currentChargingPowerBalancingThisGN_kW += cs.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY);
                }
                v_currentNumberOfChargeRequestsBalancingThisGN += GC
                    .f_getChargePoint()
                    .getCurrentNumberOfChargeRequests();
            }
        }
        // Low pass filter
        double filterTimeScale_h = 5 * 24;
        double filterDiffGain_r = 1 / (filterTimeScale_h / timeParameters.getTimeStep_h());
        v_lowPassedLoadFilter_kW += (v_currentLoad_kW - v_currentChargingPowerBalancingThisGN_kW - v_lowPassedLoadFilter_kW) * filterDiffGain_r;
        // v_lowPassedLoadFilter_kW += (v_currentLoad_kW - v_lowPassedLoadFilter_kW) * filterDiffGain_r;
    }

    public int f_getCurrentNumberOfChargeRequestsBalancingThisGN() {
        return v_currentNumberOfChargeRequestsBalancingThisGN;
    }

    public double f_getCurrentChargingPowerBalancingThisGN_kW() {
        return v_currentChargingPowerBalancingThisGN_kW;
    }

    public double f_calculateHeatNodeTransportLoss_kW(double latConnectedGN, double lonConnectedGN) {
        double totalDist_m =
                GISUtil.calculateManhattanDistance_m(p_latitude, p_longitude, latConnectedGN, lonConnectedGN);
        double heatLoss_kW = totalDist_m * p_heatLossFactorTransport_kWpm;

        return heatLoss_kW;
    }

    void f_sumLoads() {
        v_currentLoad_kW = 0;
        v_currentLoss_kW = 0;
        // determine the net energy flows from all subconnections by nodetype
        for (GridNode connectedGN : c_connectedGridNodes) {
            v_currentLoad_kW += connectedGN.v_currentLoad_kW;
            if (p_energyCarrier == OL_EnergyCarriers.HEAT && p_parentNodeID != null) {
                double heatLoss_kW = 0;
                heatLoss_kW = f_calculateHeatNodeTransportLoss_kW(connectedGN.p_latitude, connectedGN.p_longitude);
                v_currentLoad_kW += heatLoss_kW;
                v_currentLoss_kW += heatLoss_kW;
            }
        }

        for (GridConnection GC : c_connectedGridConnections) {
            v_currentLoad_kW += GC.fm_currentBalanceFlows_kW.get(p_energyCarrier);
            if (p_energyCarrier == OL_EnergyCarriers.HEAT && p_parentNodeID != null) {
                double heatLoss_kW = p_heatLossFactorDistribution_kW;
                v_currentLoad_kW += heatLoss_kW;
                v_currentLoss_kW += heatLoss_kW;
            }
        }
    }
}
