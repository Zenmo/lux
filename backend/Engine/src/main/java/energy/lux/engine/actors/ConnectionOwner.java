package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.dataclasses.contracts.*;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.util.*;

public class ConnectionOwner extends Actor {
    public EnergyModel energyModel;
    public ZLink connections = new ZLink();
    public ZLink energySupplier = new ZLink();
    public Agent v_energySupplierDistrictHeat;
    public J_ActorData j_ActorData;
    public double v_electricityVariablePrice_eurpkWh;
    public TreeMap<Double, Double> v_priceBandsDelivery;
    public double v_currentNodalPrice_eurpkWh = 0;
    public J_DeliveryContract v_contractDelivery;
    public J_TransportContract v_contractTransport;
    public J_TaxContract v_contractTax;
    public J_ConnectionContract v_contractConnection;
    public TreeMap<Double, Double> v_priceBandsTransport;
    public TreeMap<Double, Double> v_priceBandsTax;
    public double v_methanePrice_eurpkWh;
    public double v_hydrogenPrice_eurpkWh;
    public double v_heatPrice_eurpkWh;
    public EnergyCoop p_coopParent;
    @JsonIgnore public tools.jackson.databind.node.ArrayNode p_actorContractList;
    public Actor p_electricitySupplier;
    public Actor p_gridOperator;
    public Actor p_methaneSupplier;
    public Actor p_hydrogenSupplier;
    public Actor p_heatSupplier;
    public boolean p_detailedCompany;
    public String p_energySupplierID;
    public String p_energyCoopID;
    public boolean b_dataSharingAgreed;
    public boolean b_dataIsAccessible;
    public ArrayList<J_Contract> c_actorContracts = new ArrayList<>();
    public ArrayList<GridConnection> c_ownedGridConnections = new ArrayList<>();
    public ArrayList<GIS_Building> c_ownedBuildings = new ArrayList<>();

    public void f_resetStates() {
        // Reset energytotals
        // v_totalElectricityUsed_kWh = v_totalHeatUsed_kWh = v_totalMethaneUsed_kWh =
        // v_totalHydrogenUsed_kWh = v_totalPetroleumFuelUsed_kWh = 0;
        // Reset finances
        // v_balanceElectricity_eur = v_balanceElectricityDelivery_eur =
        // v_balanceElectricityTransport_eur = v_balanceElectricityTax_eur = 0;
    }

    public ArrayList<GridConnection> f_getOwnedGridConnections() {
        return this.c_ownedGridConnections;
    }

    // ---- AdditionalClassCode ----
    @Override
    public void onCreate() {
        super.onCreate();

        energyModel.c_actors.add(this);
        energyModel.c_connectionOwners.add(this);
    }

    // ---- Functions ----
    public void f_connectToChild(GridConnection ConnectingChildNode) {
        c_ownedGridConnections.add(ConnectingChildNode);
        // v_ownedGridConnection = ConnectingChildNode;
        // traceln("f_connectToChild in connectionOwner agent, connection contract type: " +
        // v_contractConnection.connectionContractType);
        /*if (v_contractConnection.connectionContractType.equals(OL_ConnectionContractType.NFATO)) {
    	ConnectingChildNode.v_enable_nfATO_b = true;
    	ConnectingChildNode.p_nfatoStart_h = v_contractConnection.nfATOstart_h;
    	ConnectingChildNode.p_nfatoEnd_h = v_contractConnection.nfATOend_h;
    	ConnectingChildNode.p_nfatoLvl_kW = v_contractConnection.nfATOpower_kW;
    	traceln("Setting nfATO TRUE for gridConnection: " + ConnectingChildNode.p_gridNodeID);
    }*/
    }

    void f_connectToParentActor() {
        // f_setContractValues();
        // f_setInitPriceBands();
        // Connect to the coop that supplies this owner, if there is one
        // traceln(p_actorID + " is looking for its supplier");
        if (v_contractDelivery == null) {
            throw new RuntimeException(String.format("Actor %s has no delivery contract", p_actorID));
        }
        EnergyCoop mySupplier = findFirst(energyModel.pop_energyCoops, p -> p.p_actorID.equals(
                v_contractDelivery.contractScope
        ));
        if (mySupplier != null) {
            mySupplier.f_connectToChild(this, OL_EnergyCarriers.ELECTRICITY);
            p_coopParent = mySupplier;
            p_electricitySupplier = mySupplier;
        } else {
            /*traceln(
      	"Connection owner %s --> f_connectToParentActor --> no parent actor found, this should not be happening. contract holder: %s, parent: %s",
      	this,
      	v_contractDelivery.contractHolder,
      	v_contractDelivery.contractScope
      );*/
        }
        // Connect to grid operator (can be a Coop!)
        if (v_contractTransport == null) {
            throw new RuntimeException(String.format("Actor %s has no transport contract", p_actorID));
        }
        Actor myGridoperator =
                findFirst(energyModel.pop_gridOperators, p -> p.p_actorID.equals(v_contractTransport.contractScope));
        if (myGridoperator == null) {
            myGridoperator = findFirst(energyModel.pop_energyCoops, p -> p.p_actorID.equals(
                    v_contractTransport.contractScope
            ));
        }

        if (myGridoperator != null) {
            p_gridOperator = myGridoperator;
        } else {
            /*traceln(
          "Connection owner --> f_connectToParentActor --> no grid operator found, this should not be happening. contract holder: %s, operator: %s",
          v_contractTransport.contractHolder,
          v_contractTransport.contractScope
      );*/
        }
        // traceln(p_actorID + " finished looking for supplier");
    }

    public void f_updateIncentives() {
        if (v_contractDelivery.deliveryContractType == OL_DeliveryContractType.ELECTRICITY_VARIABLE) {
            if (p_electricitySupplier instanceof EnergyCoop) {
                v_electricityVariablePrice_eurpkWh = ((EnergyCoop) p_electricitySupplier).f_getVariableEnergyPrice();
            }
        }
        // Transport pricing (nodal pricing) is 'pushed' to the connectionOwner from the GridNode, so
        // don't have to ask for the price here.
        /*if (v_contractTransport.transportContractType.equals(OL_TransportContractType.NODALPRICING)) {
    	if (p_gridOperator instanceof GridOperator) {
    		v_electricityVariablePrice_eurpkWh = ((GridOperator)p_gridOperator).f_getVariableEnergyPrice(v_electricityContractType, false);
    	} else if (p_gridOperator instanceof EnergyCoop) {
    		v_electricityVariablePrice_eurpkWh = ((EnergyCoop)p_gridOperator).f_getEnergyPrice(v_electricityContractType, false);
    	}
    }*/
        // f_setElectricityPriceBands();
    }

    void f_setContractValues() {
        double methaneDeliveryPrice_eurpkWh = 0.0;
        double methaneDeliveryTax_eurpkWh = 0.0;
        double methaneVAT_pct = 0.0;
        double hydrogenDeliveryPrice_eurpkWh = 0.0;
        double hydrogenDeliveryTax_eurpkWh = 0.0;
        double hydrogenVAT_pct = 0.0;
        double heatDeliveryPrice_eurpkWh = 0.0;
        double heatDeliveryTax_eurpkWh = 0.0;
        double heatVAT_pct = 0.0;
        String defaultSupplier = "defaultSupplier";
        if (p_energyCoopID != null) {
            defaultSupplier = p_energyCoopID;
        }
        String defaultGridOperator = "defaultGridOperator";
        String defaultGovernmentLayer = "defaultGovernmentLayer";
        double annualFee_eur = 0;
        double deliveryPrice_eurpkWh = 0.2;
        double feedinPrice_eurpkWh = 0.2;
        double bandwidthTreshold_kW = 0.0;
        double bandwidthTariff_eurpkWh = 0.0;
        double nfATOstart_h = 0.0;
        double nfATOend_h = 0.0;
        double nfATOcapacity_kW = 0.0;
        double taxDelivery_eurpkWh = 0.13;
        double taxFeedin_eurpkWh = 0.0;
        double proportionalTax_pct = 21;
        /*if (p_actorID.equals("logistics0owner")){
    	v_contractDelivery = new J_DeliveryContract("coop1", OL_DeliveryContractType.ELECTRICITY_FIXED, OL_EnergyCarriers.ELECTRICITY, deliveryPrice_eurpkWh, feedinPrice_eurpkWh, annualFee_eur);
    } else {
    	v_contractDelivery = new J_DeliveryContract(defaultSupplier, OL_DeliveryContractType.ELECTRICITY_FIXED, OL_EnergyCarriers.ELECTRICITY, deliveryPrice_eurpkWh, feedinPrice_eurpkWh, annualFee_eur);
    }*/
        v_contractDelivery = new J_DeliveryContract(
                defaultSupplier,
                OL_DeliveryContractType.ELECTRICITY_FIXED,
                OL_EnergyCarriers.ELECTRICITY,
                deliveryPrice_eurpkWh,
                feedinPrice_eurpkWh,
                annualFee_eur
        );

        v_contractTransport = new J_TransportContract(
                defaultGridOperator,
                OL_TransportContractType.DEFAULT,
                OL_EnergyCarriers.ELECTRICITY,
                bandwidthTreshold_kW,
                bandwidthTariff_eurpkWh,
                annualFee_eur
        );

        v_contractConnection = new J_ConnectionContract(
                defaultGridOperator,
                OL_ConnectionContractType.DEFAULT,
                OL_EnergyCarriers.ELECTRICITY,
                nfATOstart_h,
                nfATOend_h,
                nfATOcapacity_kW,
                annualFee_eur
        );

        v_contractTax = new J_TaxContract(
                defaultGovernmentLayer,
                OL_EnergyCarriers.ELECTRICITY,
                taxDelivery_eurpkWh,
                taxFeedin_eurpkWh,
                proportionalTax_pct,
                annualFee_eur
        );

        c_actorContracts.add(v_contractDelivery);
        c_actorContracts.add(v_contractTransport);
        c_actorContracts.add(v_contractConnection);
        c_actorContracts.add(v_contractTax);
        // Calculate nett gas and hydrogen price
        v_methanePrice_eurpkWh = (methaneDeliveryPrice_eurpkWh + methaneDeliveryTax_eurpkWh) * (1 + methaneVAT_pct);
        v_hydrogenPrice_eurpkWh = (hydrogenDeliveryPrice_eurpkWh + hydrogenDeliveryTax_eurpkWh) * (1
                + hydrogenVAT_pct);
        v_heatPrice_eurpkWh = (heatDeliveryPrice_eurpkWh + heatDeliveryTax_eurpkWh) * (1 + heatVAT_pct);
    }

    double f_getElectricityPrice(double currentPowerDrawn_kW) {
        double price_eurpkWh = 0;
        if (currentPowerDrawn_kW >= 0) {
            // Delivery
            /*if( v_priceBandsDelivery.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += v_priceBandsDelivery.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += v_priceBandsDelivery.ceilingEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += v_contractDelivery.deliveryPrice_eurpkWh + v_electricityVariablePrice_eurpkWh;
            // Transport
            /*if( v_priceBandsTransport.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += v_priceBandsTransport.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += v_priceBandsTransport.ceilingEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += v_currentNodalPrice_eurpkWh;
            // Tax
            /*if( v_priceBandsTax.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += v_priceBandsTax.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += v_priceBandsTax.ceilingEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += v_contractTax.deliveryTax_eurpkWh
                    + v_contractTax.proportionalTax_pct // * (v_contractTax.deliveryTax_eurpkWh +
            ;
            // v_currentNodalPrice_eurpkWh +
            // v_contractDelivery.deliveryPrice_eurpkWh +
            // v_electricityVariablePrice_eurpkWh)
            price_eurpkWh = price_eurpkWh * (1 + 0.01 * v_contractTax.proportionalTax_pct);
        } else {
            // Delivery
            /*if( v_priceBandsDelivery.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += v_priceBandsDelivery.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += v_priceBandsDelivery.floorEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += v_contractDelivery.feedinPrice_eurpkWh + v_electricityVariablePrice_eurpkWh;
            // Transport
            /*if( v_priceBandsTransport.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += v_priceBandsTransport.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += v_priceBandsTransport.floorEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += v_contractDelivery.deliveryPrice_eurpkWh + v_electricityVariablePrice_eurpkWh;
            // Tax
            /*if( v_priceBandsTax.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += v_priceBandsTax.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += v_priceBandsTax.floorEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += v_contractTax.feedinTax_eurpkWh
                    + v_contractTax.proportionalTax_pct // * (v_contractTax.deliveryTax_eurpkWh +
            ;
            // v_currentNodalPrice_eurpkWh +
            // v_contractDelivery.deliveryPrice_eurpkWh +
            // v_electricityVariablePrice_eurpkWh)
            price_eurpkWh = price_eurpkWh * (1 + 0.01 * v_contractTax.proportionalTax_pct);
        }
        // traceln(price_eurpkWh);
        return price_eurpkWh;
    }

    double f_getAvailablePowerAtPrice(double currentPowerDrawn_kW) {
        double // , availablePowerDelivery, availablePowerTransport, availablePowerTax =
        availablePower_kW;
        // 0;
        /*if( currentPowerDrawn_kW >= 0 ){
    	// Check if one of the pricebands is at a 'breakpoint'
    	if( currentPowerDrawn_kW == v_priceBandsDelivery.ceilingKey( currentPowerDrawn_kW )){
    		availablePowerDelivery = v_priceBandsDelivery.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	} 	else {
    		availablePowerDelivery = v_priceBandsDelivery.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	if( currentPowerDrawn_kW == v_priceBandsTransport.ceilingKey( currentPowerDrawn_kW )){
    		availablePowerTransport = v_priceBandsTransport.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	} 	else {
    		availablePowerTransport = v_priceBandsTransport.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	if( currentPowerDrawn_kW == v_priceBandsTax.ceilingKey( currentPowerDrawn_kW )){
    		availablePowerTax = v_priceBandsTax.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	} 	else {
    		availablePowerTax = v_priceBandsTax.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    }
    else {
    	if( currentPowerDrawn_kW == v_priceBandsDelivery.floorKey( currentPowerDrawn_kW )){
    		availablePowerDelivery = v_priceBandsDelivery.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	else {
    		availablePowerDelivery = v_priceBandsDelivery.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}

    	if( currentPowerDrawn_kW == v_priceBandsTransport.floorKey( currentPowerDrawn_kW )){
    		availablePowerTransport = v_priceBandsTransport.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	else {
    		availablePowerTransport = v_priceBandsTransport.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}

    	if( currentPowerDrawn_kW == v_priceBandsTax.floorKey( currentPowerDrawn_kW )){
    		availablePowerTax = v_priceBandsTax.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	else {
    		availablePowerTax = v_priceBandsTax.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    }*/
        // availablePower = min(min(availablePowerDelivery, availablePowerTransport),
        // availablePowerTax);
        if (currentPowerDrawn_kW >= 0) {
            // Only check if current power is positive or negative
            // 'Infinite', in this case 10 TW. Something else should be the limiting factor on
            availablePower_kW = 1e10;
            // power.
        } else {
            availablePower_kW = -currentPowerDrawn_kW;
        }
        // traceln("Still using treemaps in f_getAvailablePowerAtPrice!");
        return availablePower_kW;
    }

    double f_getAveragedElectricityPrice(double baseDemand_kW, double requestedPower_kW) {
        double price_eurph = 0;
        double availablePower_kW = 0;
        double addedPrice_eurpkWh;
        double addedPower_kW;
        double currentPowerRequestLevel_kW;

        boolean isDemandMet = false;
        double loopcount = 1;
        // traceln( " ");
        // traceln( "starting demand: " + baseDemand_kW);
        // traceln("Power request: " + requestedPower_kW);
        while (!isDemandMet) {
            // Loop door de treemap tot je requestedPower_kW bereikt
            // traceln( " ");
            // traceln( "loop " + loopcount + ", available Power: " + availablePower_kW);
            currentPowerRequestLevel_kW = roundToDecimal(availablePower_kW + baseDemand_kW, 5);
            // traceln("Current power request level = " + currentPowerRequestLevel_kW) ;
            addedPrice_eurpkWh = f_getElectricityPrice(currentPowerRequestLevel_kW);
            addedPower_kW = f_getAvailablePowerAtPrice(currentPowerRequestLevel_kW);
            // traceln("Added power " + addedPower_kW);
            if (addedPower_kW + availablePower_kW >= requestedPower_kW) {
                addedPower_kW = requestedPower_kW - availablePower_kW;
                price_eurph += addedPrice_eurpkWh * addedPower_kW;
                isDemandMet = true;
            } else {
                availablePower_kW += addedPower_kW;
                price_eurph += addedPrice_eurpkWh * addedPower_kW;
                loopcount += 1;
            }
            // traceln("price added " + addedPrice_eurpkWh);
        }
        // traceln("total price " + price_eurph);
        // getEngine().pause();
        traceln("Still using treemaps in f_getAveragedElectricityPrice!");

        return price_eurph / requestedPower_kW;
    }

    double f_getMethanePrice() {
        if (v_methanePrice_eurpkWh == 0.0) {
            throw new IllegalStateException(
                    "Missing methane contracts! No methane price available for this connection!"
            );
        }
        return v_methanePrice_eurpkWh;
    }

    double f_getHydrogenPrice() {
        if (v_hydrogenPrice_eurpkWh == 0.0) {
            throw new IllegalStateException(
                    "Missing hydrogen contracts! No hydrogen price available for this connection!"
            );
        }
        return v_hydrogenPrice_eurpkWh;
    }

    public void f_initialize() {
        // What happens if this function is triggered multiple times per connectionOwner?
        f_setContractValues();
        f_connectToParentActor();
    }
}
