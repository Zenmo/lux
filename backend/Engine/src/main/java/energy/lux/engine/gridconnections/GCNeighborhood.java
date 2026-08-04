package energy.lux.engine.gridconnections;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.energyassets.J_EAConversionGasCHP;

public class GCNeighborhood extends GridConnection {
    // PHASE2B port-gap fix: removed the extractor's shadow of GridConnection.energyModel/connections
    // (kept the subtype-specific fields below).
    public int v_nbCurrentHouseholdsWithBattery;
    public double v_SOC_setp_fr_offset_balance = 0.6;
    public double v_FeedbackGain_kWpSOC_factor_balance = 0.4;
    public double v_SOC_setp_fr_price = 0.5;
    public double v_priceGain_kWhpeur = 2;
    public double v_batteryMoneyMade_euro = 0;
    public double v_currentLoadLowPassed_kW;
    public int p_nbCompaniesTotal;
    public int p_nbHouseholds;
    public String p_municipalityCode;
    public int p_nbServices;
    public int p_nbIndustry;
    public int p_nbAgriculture;
    public boolean p_ignoreGridCapacityBattery;
    public J_EAConversionGasCHP p_chpAsset;

    // ---- AdditionalClassCode ----
    @Override
    public void f_resetSpecificGCStates() {
        f_resetSpecificGCStates_override();
    }

    // ---- Functions ----
    void f_resetSpecificGCStates_override() {
        v_batteryMoneyMade_euro = 0;
        v_currentLoadLowPassed_kW = 0;
    }
}
