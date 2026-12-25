package energy.lux.engine.dataclasses.contracts;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.optionlists.*;
import java.io.*;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public class Contract implements Serializable {
    /*
@JsonSubTypes({
    @JsonSubTypes.Type(value = DeliveryContract.class, name = "DeliveryContract"),
    @JsonSubTypes.Type(value = ConnectionContract.class, name = "ConnectionContract"),
    @JsonSubTypes.Type(value = TransportContract.class, name = "TransportContract"),
    @JsonSubTypes.Type(value = TaxContract.class, name = "TaxContract"),
})
*/
    public String // Kan energySupplier of Coop zijn  (dus kan niet specifieker zijn dan 'String'
    contractScope;
    // hier, tenzij we Interfaces gaan gebruiken. ('Implements energy supplier')
    public OL_EnergyCarriers energyCarrier;
    // public OL_ContractType contractType;
    public double EnergyTransactionVolume_kWh = 0;
    public double FinancialTransactionVolume_eur = 0;
    public String contractHolder;
    public double annualFee_eur = 0;

    public Contract() {
    }

    /**
     * Constructor initializing the fields
     */
    public Contract(String contractScope, OL_EnergyCarriers energyCarrier) {
        // ID of actor that is the other 'end' of this contract.
        this.contractScope = contractScope;
        // this.contractType = contractType; // Fixed or variable energy price?
        this.energyCarrier = energyCarrier;
    }

    @Override
    public String toString() {
        return "type = " + this.getClass().toString() + " " + "contractScope = " + contractScope + " ";
    }
}
