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
    public double nonFirmContractStart_h = 0;
    public double nonFirmContractEnd_h = 0;
    public double nonFirmContractPower_kW = 0;
    public double index;

    public ConnectionContract() {
    }

    /**
     * Constructor initializing the fields
     */
    public ConnectionContract(
            String contractScope,
            OL_ConnectionContractType contractType,
            OL_EnergyCarriers energyCarrier,
            double nonFirmContractStart_h,
            double nonFirmContractEnd_h,
            double nonFirmContractPower_kW,
            double annualFee_eur
    ) {
        // ID of actor that is the other 'end' of this contract.
        this.contractScope = contractScope;
        // Fixed or variable energy price?
        this.connectionContractType = contractType;
        this.energyCarrier = energyCarrier;
        this.nonFirmContractStart_h = nonFirmContractStart_h;
        this.nonFirmContractEnd_h = nonFirmContractEnd_h;
        this.nonFirmContractPower_kW = nonFirmContractPower_kW;
        // this.contractType = OL_ContractType.CONNECTION;
        this.annualFee_eur = annualFee_eur;
    }
}
