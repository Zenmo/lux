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
import energy.lux.engine.gis.GISBuilding;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.util.*;

public class ConnectionOwner extends Actor {
    public EnergyModel energyModel;
    public AgentLink connections = new AgentLink();
    public double electricityVariablePrice_eurpkWh;
    public TreeMap<Double, Double> priceBandsDelivery;
    public double currentNodalPrice_eurpkWh = 0;
    public DeliveryContract contractDelivery;
    public TransportContract contractTransport;
    public TaxContract contractTax;
    public ConnectionContract contractConnection;
    public TreeMap<Double, Double> priceBandsTransport;
    public TreeMap<Double, Double> priceBandsTax;
    public double methanePrice_eurpkWh;
    public double hydrogenPrice_eurpkWh;
    public double heatPrice_eurpkWh;
    public EnergyCoop coopParent;
    @JsonIgnore public tools.jackson.databind.node.ArrayNode actorContractList;
    public Actor electricitySupplier;
    public Actor gridOperator;
    public Actor methaneSupplier;
    public Actor hydrogenSupplier;
    public Actor heatSupplier;
    public boolean detailedCompany;
    public String energyCoopID;
    public boolean dataSharingAgreed = true;
    public boolean dataIsAccessible = true;
    public ArrayList<Contract> actorContracts = new ArrayList<>();
    public ArrayList<GridConnection> ownedGridConnections = new ArrayList<>();
    public ArrayList<GISBuilding> ownedBuildings = new ArrayList<>();

    public void resetStates() {
        // Reset energytotals
        // totalElectricityUsed_kWh = totalHeatUsed_kWh = totalMethaneUsed_kWh =
        // totalHydrogenUsed_kWh = totalPetroleumFuelUsed_kWh = 0;
        // Reset finances
        // balanceElectricity_eur = balanceElectricityDelivery_eur =
        // balanceElectricityTransport_eur = balanceElectricityTax_eur = 0;
    }

    public ArrayList<GridConnection> getOwnedGridConnections() {
        return this.ownedGridConnections;
    }

    // ---- AdditionalClassCode ----
    @Override
    public void onCreate() {
        super.onCreate();

        energyModel.actors.add(this);
        energyModel.connectionOwners.add(this);
    }

    // ---- Functions ----
    public void connectToChild(GridConnection connectingChildNode) {
        ownedGridConnections.add(connectingChildNode);
        // ownedGridConnection = connectingChildNode;
        // traceln("connectToChild in connectionOwner agent, connection contract type: " +
        // contractConnection.connectionContractType);
        /*if (contractConnection.connectionContractType.equals(OL_ConnectionContractType.NFATO)) {
    	connectingChildNode.enableNonFirmContract = true;
    	connectingChildNode.nonFirmContractStart_h = contractConnection.nonFirmContractStart_h;
    	connectingChildNode.nonFirmContractEnd_h = contractConnection.nonFirmContractEnd_h;
    	connectingChildNode.nonFirmContractLevel_kW = contractConnection.nonFirmContractPower_kW;
    	traceln("Setting nfATO TRUE for gridConnection: " + connectingChildNode.gridNodeID);
    }*/
    }

    void connectToParentActor() {
        // setContractValues();
        // setInitPriceBands();
        // Connect to the coop that supplies this owner, if there is one
        // traceln(actorID + " is looking for its supplier");
        if (contractDelivery == null) {
            throw new RuntimeException(String.format("Actor %s has no delivery contract", actorID));
        }
        EnergyCoop mySupplier = findFirst(energyModel.energyCoops, p -> p.actorID.equals(
                contractDelivery.contractScope
        ));
        if (mySupplier != null) {
            mySupplier.connectToChild(this, OL_EnergyCarriers.ELECTRICITY);
            coopParent = mySupplier;
            electricitySupplier = mySupplier;
        } else {
            /*traceln(
      	"Connection owner %s --> connectToParentActor --> no parent actor found, this should not be happening. contract holder: %s, parent: %s",
      	this,
      	contractDelivery.contractHolder,
      	contractDelivery.contractScope
      );*/
        }
        // Connect to grid operator (can be a Coop!)
        if (contractTransport == null) {
            throw new RuntimeException(String.format("Actor %s has no transport contract", actorID));
        }
        Actor myGridoperator =
                findFirst(energyModel.gridOperators, p -> p.actorID.equals(contractTransport.contractScope));
        if (myGridoperator == null) {
            myGridoperator = findFirst(energyModel.energyCoops, p -> p.actorID.equals(
                    contractTransport.contractScope
            ));
        }

        if (myGridoperator != null) {
            gridOperator = myGridoperator;
        } else {
            /*traceln(
          "Connection owner --> connectToParentActor --> no grid operator found, this should not be happening. contract holder: %s, operator: %s",
          contractTransport.contractHolder,
          contractTransport.contractScope
      );*/
        }
        // traceln(actorID + " finished looking for supplier");
    }

    public void updateIncentives() {
        if (contractDelivery.deliveryContractType == OL_DeliveryContractType.ELECTRICITY_VARIABLE) {
            if (electricitySupplier instanceof EnergyCoop) {
                electricityVariablePrice_eurpkWh = ((EnergyCoop) electricitySupplier).getVariableEnergyPrice();
            }
        }
        // Transport pricing (nodal pricing) is 'pushed' to the connectionOwner from the GridNode, so
        // don't have to ask for the price here.
        /*if (contractTransport.transportContractType.equals(OL_TransportContractType.NODALPRICING)) {
    	if (gridOperator instanceof GridOperator) {
    		electricityVariablePrice_eurpkWh = ((GridOperator)gridOperator).getVariableEnergyPrice(electricityContractType, false);
    	} else if (gridOperator instanceof EnergyCoop) {
    		electricityVariablePrice_eurpkWh = ((EnergyCoop)gridOperator).getEnergyPrice(electricityContractType, false);
    	}
    }*/
        // setElectricityPriceBands();
    }

    void setContractValues() {
        double methaneDeliveryPrice_eurpkWh = 0.0;
        double methaneDeliveryTax_eurpkWh = 0.0;
        double methaneValueAddedTax_pct = 0.0;
        double hydrogenDeliveryPrice_eurpkWh = 0.0;
        double hydrogenDeliveryTax_eurpkWh = 0.0;
        double hydrogenValueAddedTax_pct = 0.0;
        double heatDeliveryPrice_eurpkWh = 0.0;
        double heatDeliveryTax_eurpkWh = 0.0;
        double heatValueAddedTax_pct = 0.0;
        String defaultSupplier = "defaultSupplier";
        if (energyCoopID != null) {
            defaultSupplier = energyCoopID;
        }
        String defaultGridOperator = "defaultGridOperator";
        String defaultGovernmentLayer = "defaultGovernmentLayer";
        double annualFee_eur = 0;
        double deliveryPrice_eurpkWh = 0.2;
        double feedinPrice_eurpkWh = 0.2;
        double bandwidthThreshold_kW = 0.0;
        double bandwidthTariff_eurpkWh = 0.0;
        double nonFirmContractStart_h = 0.0;
        double nonFirmContractEnd_h = 0.0;
        double nonFirmContractCapacity_kW = 0.0;
        double taxDelivery_eurpkWh = 0.13;
        double taxFeedin_eurpkWh = 0.0;
        double proportionalTax_pct = 21;
        /*if (actorID.equals("logistics0owner")){
    	contractDelivery = new DeliveryContract("coop1", OL_DeliveryContractType.ELECTRICITY_FIXED, OL_EnergyCarriers.ELECTRICITY, deliveryPrice_eurpkWh, feedinPrice_eurpkWh, annualFee_eur);
    } else {
    	contractDelivery = new DeliveryContract(defaultSupplier, OL_DeliveryContractType.ELECTRICITY_FIXED, OL_EnergyCarriers.ELECTRICITY, deliveryPrice_eurpkWh, feedinPrice_eurpkWh, annualFee_eur);
    }*/
        contractDelivery = new DeliveryContract(
                defaultSupplier,
                OL_DeliveryContractType.ELECTRICITY_FIXED,
                OL_EnergyCarriers.ELECTRICITY,
                deliveryPrice_eurpkWh,
                feedinPrice_eurpkWh,
                annualFee_eur
        );

        contractTransport = new TransportContract(
                defaultGridOperator,
                OL_TransportContractType.DEFAULT,
                OL_EnergyCarriers.ELECTRICITY,
                bandwidthThreshold_kW,
                bandwidthTariff_eurpkWh,
                annualFee_eur
        );

        contractConnection = new ConnectionContract(
                defaultGridOperator,
                OL_ConnectionContractType.DEFAULT,
                OL_EnergyCarriers.ELECTRICITY,
                nonFirmContractStart_h,
                nonFirmContractEnd_h,
                nonFirmContractCapacity_kW,
                annualFee_eur
        );

        contractTax = new TaxContract(
                defaultGovernmentLayer,
                OL_EnergyCarriers.ELECTRICITY,
                taxDelivery_eurpkWh,
                taxFeedin_eurpkWh,
                proportionalTax_pct,
                annualFee_eur
        );

        actorContracts.add(contractDelivery);
        actorContracts.add(contractTransport);
        actorContracts.add(contractConnection);
        actorContracts.add(contractTax);
        // Calculate nett gas and hydrogen price
        methanePrice_eurpkWh = (methaneDeliveryPrice_eurpkWh + methaneDeliveryTax_eurpkWh) * (1 + methaneValueAddedTax_pct);
        hydrogenPrice_eurpkWh = (hydrogenDeliveryPrice_eurpkWh + hydrogenDeliveryTax_eurpkWh) * (1
                + hydrogenValueAddedTax_pct);
        heatPrice_eurpkWh = (heatDeliveryPrice_eurpkWh + heatDeliveryTax_eurpkWh) * (1 + heatValueAddedTax_pct);
    }

    double getElectricityPrice(double currentPowerDrawn_kW) {
        double price_eurpkWh = 0;
        if (currentPowerDrawn_kW >= 0) {
            // Delivery
            /*if( priceBandsDelivery.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += priceBandsDelivery.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += priceBandsDelivery.ceilingEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += contractDelivery.deliveryPrice_eurpkWh + electricityVariablePrice_eurpkWh;
            // Transport
            /*if( priceBandsTransport.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += priceBandsTransport.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += priceBandsTransport.ceilingEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += currentNodalPrice_eurpkWh;
            // Tax
            /*if( priceBandsTax.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += priceBandsTax.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += priceBandsTax.ceilingEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += contractTax.deliveryTax_eurpkWh
                    + contractTax.proportionalTax_pct // * (contractTax.deliveryTax_eurpkWh +
            ;
            // currentNodalPrice_eurpkWh +
            // contractDelivery.deliveryPrice_eurpkWh +
            // electricityVariablePrice_eurpkWh)
            price_eurpkWh = price_eurpkWh * (1 + 0.01 * contractTax.proportionalTax_pct);
        } else {
            // Delivery
            /*if( priceBandsDelivery.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += priceBandsDelivery.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += priceBandsDelivery.floorEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += contractDelivery.feedinPrice_eurpkWh + electricityVariablePrice_eurpkWh;
            // Transport
            /*if( priceBandsTransport.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += priceBandsTransport.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += priceBandsTransport.floorEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += contractDelivery.deliveryPrice_eurpkWh + electricityVariablePrice_eurpkWh;
            // Tax
            /*if( priceBandsTax.ceilingKey(currentPowerDrawn_kW) == currentPowerDrawn_kW ){
      	price += priceBandsTax.higherEntry( currentPowerDrawn_kW ).getValue();
      }
      else{
      	price += priceBandsTax.floorEntry( currentPowerDrawn_kW ).getValue();
      }*/
            price_eurpkWh += contractTax.feedinTax_eurpkWh
                    + contractTax.proportionalTax_pct // * (contractTax.deliveryTax_eurpkWh +
            ;
            // currentNodalPrice_eurpkWh +
            // contractDelivery.deliveryPrice_eurpkWh +
            // electricityVariablePrice_eurpkWh)
            price_eurpkWh = price_eurpkWh * (1 + 0.01 * contractTax.proportionalTax_pct);
        }
        // traceln(price_eurpkWh);
        return price_eurpkWh;
    }

    double getAvailablePowerAtPrice(double currentPowerDrawn_kW) {
        double // , availablePowerDelivery, availablePowerTransport, availablePowerTax =
        availablePower_kW;
        // 0;
        /*if( currentPowerDrawn_kW >= 0 ){
    	// Check if one of the pricebands is at a 'breakpoint'
    	if( currentPowerDrawn_kW == priceBandsDelivery.ceilingKey( currentPowerDrawn_kW )){
    		availablePowerDelivery = priceBandsDelivery.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	} 	else {
    		availablePowerDelivery = priceBandsDelivery.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	if( currentPowerDrawn_kW == priceBandsTransport.ceilingKey( currentPowerDrawn_kW )){
    		availablePowerTransport = priceBandsTransport.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	} 	else {
    		availablePowerTransport = priceBandsTransport.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	if( currentPowerDrawn_kW == priceBandsTax.ceilingKey( currentPowerDrawn_kW )){
    		availablePowerTax = priceBandsTax.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	} 	else {
    		availablePowerTax = priceBandsTax.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    }
    else {
    	if( currentPowerDrawn_kW == priceBandsDelivery.floorKey( currentPowerDrawn_kW )){
    		availablePowerDelivery = priceBandsDelivery.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	else {
    		availablePowerDelivery = priceBandsDelivery.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}

    	if( currentPowerDrawn_kW == priceBandsTransport.floorKey( currentPowerDrawn_kW )){
    		availablePowerTransport = priceBandsTransport.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	else {
    		availablePowerTransport = priceBandsTransport.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}

    	if( currentPowerDrawn_kW == priceBandsTax.floorKey( currentPowerDrawn_kW )){
    		availablePowerTax = priceBandsTax.higherKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
    	}
    	else {
    		availablePowerTax = priceBandsTax.ceilingKey( currentPowerDrawn_kW ) - currentPowerDrawn_kW;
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
        // traceln("Still using treemaps in getAvailablePowerAtPrice!");
        return availablePower_kW;
    }

    double getAveragedElectricityPrice(double baseDemand_kW, double requestedPower_kW) {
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
            addedPrice_eurpkWh = getElectricityPrice(currentPowerRequestLevel_kW);
            addedPower_kW = getAvailablePowerAtPrice(currentPowerRequestLevel_kW);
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
        traceln("Still using treemaps in getAveragedElectricityPrice!");

        return price_eurph / requestedPower_kW;
    }

    double getMethanePrice() {
        if (methanePrice_eurpkWh == 0.0) {
            throw new IllegalStateException(
                    "Missing methane contracts! No methane price available for this connection!"
            );
        }
        return methanePrice_eurpkWh;
    }

    double getHydrogenPrice() {
        if (hydrogenPrice_eurpkWh == 0.0) {
            throw new IllegalStateException(
                    "Missing hydrogen contracts! No hydrogen price available for this connection!"
            );
        }
        return hydrogenPrice_eurpkWh;
    }

    public void initialize() {
        // What happens if this function is triggered multiple times per connectionOwner?
        setContractValues();
        connectToParentActor();
    }
}
