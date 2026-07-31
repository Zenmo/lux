package energy.lux.Engine;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

public class GCUtility extends GridConnection {
    // PHASE2B port-gap fix: removed the extractor's shadow of GridConnection.energyModel/connections
    // (re-emitted inherited container-link fields broke the loader's gc.energyModel wiring — see the
    // note
    // on GCEnergyProduction). This subtype inherits them now.
    // ---- AdditionalClassCode ----
    // ---- Functions ----
}
