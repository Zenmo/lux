package energy.lux.Engine.DataClasses;

import energy.lux.Engine.OptionLists.OL_ConnectionContractType;
import energy.lux.Engine.OptionLists.OL_ContractType;
import energy.lux.Engine.OptionLists.OL_EnergyCarriers;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import java.io.*;

/**
 * J_ConnectionContract
 */
public class J_ConnectionContract extends J_Contract implements Serializable {
    // public String contractScope; // Kan energySupplier of Coop zijn
    // Fixed of variable
    public OL_ConnectionContractType connectionContractType;
    public double nfATOstart_h = 0;
    public double nfATOend_h = 0;
    public double nfATOpower_kW = 0;
    public double idx;

    public J_ConnectionContract() {
    }

    /**
     * Constructor initializing the fields
     */
    public J_ConnectionContract(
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
