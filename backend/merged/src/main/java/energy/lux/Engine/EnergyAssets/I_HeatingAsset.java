package energy.lux.Engine.EnergyAssets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.Engine.DataStructures.J_FlowsMap;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_HeatingAsset {
    public // Map with a single entry for the energycarrier that is
    J_FlowsMap get_heatFromEnergyCarrier_kW();

    // 'burned'
    public // Map with a single entry for the energycarrier that is
    J_FlowsMap get_consumptionForHeating_kW();
    // 'burned'
}
