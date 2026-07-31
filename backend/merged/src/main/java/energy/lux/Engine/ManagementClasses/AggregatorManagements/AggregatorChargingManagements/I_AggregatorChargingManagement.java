package energy.lux.Engine.ManagementClasses.AggregatorManagements.AggregatorChargingManagements;

import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.ManagementClasses.AggregatorManagements.I_AggregatorAssetManagement;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON 👈
property = "type"
        )
public interface I_AggregatorChargingManagement extends I_AggregatorAssetManagement {
    // Get the subManagementInterface type
    default Class<? extends I_AggregatorAssetManagement> getAggregatorAssetManagementInterfaceType() {
        return I_AggregatorChargingManagement.class;
    }

    void manageExternalChargingSetpoints(J_TimeVariables timeVariables);
}
