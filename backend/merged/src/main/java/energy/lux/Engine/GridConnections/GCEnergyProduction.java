package energy.lux.Engine.GridConnections;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.Engine.*;

public class GCEnergyProduction extends GridConnection {
    // PHASE2 port-gap fix (systemic extractor bug): the extractor re-emitted the container-link
    // fields
    // `energyModel` and `connections` (and `p_isSliderGC`) on this subclass, SHADOWING
    // GridConnection's.
    // That broke the loader's `gc.energyModel = em` wiring — the subclass field was set while
    // GridConnection.onCreate read the (null) inherited field -> NPE. AnyLogic subagents inherit base
    // fields (no shadow), so these are removed; GCEnergyProduction now correctly inherits them.
    // TODO(PHASE2B / extractor): the same shadow exists on GCEnergyConversion, GCGridBattery,
    // GCUtility,
    // GCHouse, GCPublicCharger, GCDistrictHeating, GCNeighborhood — strip on instantiation, and fix
    // extract_agents.py so re-extraction (G0.2) does not reintroduce it.
    // ---- AdditionalClassCode ----
    // ---- Functions ----
}
