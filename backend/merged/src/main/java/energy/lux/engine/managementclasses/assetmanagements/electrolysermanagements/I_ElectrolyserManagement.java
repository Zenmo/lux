package energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.managementclasses.assetmanagements.I_AssetManagement;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "type")
public interface I_ElectrolyserManagement extends I_AssetManagement {
    // Get the subManagementInterface type
    default Class<? extends I_AssetManagement> getAssetManagementInterfaceType() {
        return I_ElectrolyserManagement.class;
    }

    // Manage electrolyser
    void manageElectrolyser(J_TimeVariables timeVariables);
}
