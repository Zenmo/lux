package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.J_ActorData;
import energy.lux.engine.optionlists.OL_ContractType;

public class EnergySupplier extends Actor {
    public EnergyModel energyModel;
    public ZLink connections = new ZLink();
    public ZLink superConnection = new ZLink();
    public ZLink subConnections = new ZLink();
    public double v_currentVariableElectricityPrice_eurpkWh;
    public double v_currentBalanceClients_eur = 0;
    public double v_totalElectricitySoldToClients_kWh = 0;
    public double v_totalElectricityBoughtFromClients_kWh = 0;
    public double v_currentBalanceNat_eur = 0;
    public double v_totalElectricitySoldToNat_kWh = 0;
    public double v_totalElectricityBoughtFromNat_kWh = 0;
    public double v_currentNettElectricityVolume_kWh = 0;
    public double v_currentBalanceElectricityClients_eur;
    public double v_currentBalanceHeatClients_eur;
    public double v_currentBalanceMethaneClients_eur;
    public double v_currentBalanceHydrogenClients_eur;
    public J_ActorData j_ActorData;
    public String p_actorID;
    public String p_actorType;
    public String p_parentActorID;
    public ConnectionOwner p_parentActor;
    public double p_fixedElectricityPrice_eurpkWh;
    public double p_fixedHeatPrice_eurpkWh;
    public double p_fixedMethanePrice_eurpkWh;
    public double p_fixedHydrogenPrice_eurpkWh;
    public double p_variableElectricityPriceOverNational_eurpkWh;
    public double p_fixedFeedinTariff_eurpkWh;
    public boolean p_salderenActive;

    public double f_doEnergyTransaction(double transactionVolume_kWh, OL_ContractType contractType) {
        double transactionCostClient_eur = 0;
        double transactionCostNat_eur = 0;
        /*switch (contractType) {
    	case ELECTRICITY_FIXED:
    			transactionCostClient_eur = transactionVolume_kWh * p_fixedElectricityPrice_eurpkWh;
    			transactionCostNat_eur = - transactionVolume_kWh * v_currentVariableElectricityPrice_eurpkWh;
    			v_totalElectricitySoldToClients_kWh += max(0,transactionVolume_kWh);
    			v_totalElectricityBoughtFromClients_kWh -= min(0,transactionVolume_kWh);
    			v_currentNettElectricityVolume_kWh += transactionVolume_kWh;
    			v_currentBalanceElectricityClients_eur += transactionCostClient_eur;
    		break;
    	case ELECTRICITY_VARIABLE:
    			transactionCostClient_eur = transactionVolume_kWh * (p_variableElectricityPriceOverNational_eurpkWh + v_currentVariableElectricityPrice_eurpkWh);
    			transactionCostNat_eur = - transactionVolume_kWh * v_currentVariableElectricityPrice_eurpkWh;
    			v_currentBalanceElectricityClients_eur += transactionCostClient_eur;
    		break;
    	case HEAT_FIXED:
    			transactionCostClient_eur = transactionVolume_kWh * p_fixedHeatPrice_eurpkWh;
    			transactionCostNat_eur = - transactionVolume_kWh * 0;
    			v_currentBalanceHeatClients_eur += transactionCostClient_eur;
    		break;
    	case METHANE_FIXED:
    			transactionCostClient_eur = transactionVolume_kWh * p_fixedMethanePrice_eurpkWh;
    			transactionCostNat_eur = - transactionVolume_kWh * 0;
    			v_currentBalanceMethaneClients_eur += transactionCostClient_eur;
    		break;
    	case HYDROGEN_FIXED:
    			transactionCostClient_eur = transactionVolume_kWh * p_fixedHydrogenPrice_eurpkWh;
    			transactionCostNat_eur = - transactionVolume_kWh * 0;
    			v_currentBalanceHydrogenClients_eur += transactionCostClient_eur;
    		break;
    	default:
    		throw new IllegalStateException("Invalid contract type: " + contractType);
    }*/
        v_currentBalanceClients_eur += transactionCostClient_eur;
        return transactionCostClient_eur;
    }

    public double f_getVariableEnergyPrice() {
        return v_currentVariableElectricityPrice_eurpkWh;
    }

    public void f_updateEnergyPrice() {
        v_currentVariableElectricityPrice_eurpkWh = energyModel.nationalEnergyMarket.f_getNationalElectricityPrice_eurpMWh() / 1000;
        v_currentNettElectricityVolume_kWh = 0;
    }

    public void f_updateFinances() {
        v_totalElectricityBoughtFromNat_kWh += max(0, v_currentNettElectricityVolume_kWh);
        v_totalElectricitySoldToNat_kWh -= min(0, v_currentNettElectricityVolume_kWh);
        v_currentBalanceNat_eur -= v_currentNettElectricityVolume_kWh * v_currentVariableElectricityPrice_eurpkWh;
    }

    // ---- AdditionalClassCode ----
    // ---- Functions ----
    public void f_connectToChild(Agent ConnectingChildNode) {
        subConnections.connectTo(ConnectingChildNode);
    }
}
