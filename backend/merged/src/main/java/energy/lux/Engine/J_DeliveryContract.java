package energy.lux.Engine;

import energy.lux.Engine.DataClasses.J_Contract;

import energy.lux.Engine.OptionLists.OL_ContractType;
import energy.lux.Engine.OptionLists.OL_DeliveryContractType;
import energy.lux.Engine.OptionLists.OL_EnergyCarriers;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.io.*;

/**
 * J_DeliveryContract
 */
@JsonAutoDetect(
        // ✅ only public fields are serialized
fieldVisibility = Visibility.PROTECTED_AND_PUBLIC,
        getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE,
        setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE
        )
public class J_DeliveryContract extends J_Contract implements Serializable {
    // public String contractScope; // Kan energySupplier of Coop zijn  (dus kan niet specifieker zijn
    // dan 'String' hier, tenzij we Interfaces gaan gebruiken. ('Implements energy supplier')
    // Fixed of variable
    public OL_DeliveryContractType deliveryContractType;
    public double deliveryPrice_eurpkWh;
    public double feedinPrice_eurpkWh;

    // public double idx;
    // public OL_EnergyCarriers energyCarrier;
    /**
     * Constructor initializing the fields
     */
    public J_DeliveryContract() {
    }

    public J_DeliveryContract(
            String contractScope,
            OL_DeliveryContractType contractType,
            OL_EnergyCarriers energyCarrier,
            double deliveryPrice_eurpkWh,
            double feedinPrice_eurpkWh,
            double annualFee_eur
    ) {
        // ID of actor that is the other 'end' of this contract.
        this.contractScope = contractScope;
        // Fixed or variable energy price?
        this.deliveryContractType = contractType;
        this.energyCarrier = energyCarrier;
        this.deliveryPrice_eurpkWh = deliveryPrice_eurpkWh;
        this.feedinPrice_eurpkWh = feedinPrice_eurpkWh;
        // this.contractType = OL_ContractType.DELIVERY;
        this.annualFee_eur = annualFee_eur;
    }

    @Override
    public String toString() {
        return "type = "
                + this.getClass().toString()
                + " "
                + "contractScope = "
                + contractScope
                + " "
                + "deliveryContractType = "
                + deliveryContractType.toString()
                + " "
                + "deliveryPrice_eurpkWh = "
                + deliveryPrice_eurpkWh
                + " "
                + "feedinPrice_eurpkWh = "
                + feedinPrice_eurpkWh
                + " ";
    }
}
