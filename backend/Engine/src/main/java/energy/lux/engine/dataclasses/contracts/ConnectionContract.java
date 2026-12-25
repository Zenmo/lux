package energy.lux.engine.dataclasses.contracts;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.optionlists.*;
import java.io.*;

/**
 * ConnectionContract
 */
public class ConnectionContract extends Contract implements Serializable {
    // public String contractScope; // Kan energySupplier of Coop zijn
    // Fixed of variable
    public OL_ConnectionContractType connectionContractType;
    public double nfATOstart_h = 0;
    public double nfATOend_h = 0;
    public double nfATOpower_kW = 0;
    public double idx;

    public ConnectionContract() {
    }

    /**
     * Constructor initializing the fields
     */
    public ConnectionContract(
            String contractScope,
            OL_ConnectionContractType contractType,
            OL_EnergyCarriers energyCarrier,
            double nfATOstart_h,
            double nfATOend_h,
            double nfATOpower_kW,
            double annualFee_eur
    ) {
        // ID of actor that is the other 'end' of this contract.
        this.contractScope = contractScope;
        // Fixed or variable energy price?
        this.connectionContractType = contractType;
        this.energyCarrier = energyCarrier;
        this.nfATOstart_h = nfATOstart_h;
        this.nfATOend_h = nfATOend_h;
        this.nfATOpower_kW = nfATOpower_kW;
        // this.contractType = OL_ContractType.CONNECTION;
        this.annualFee_eur = annualFee_eur;
    }
}
