package energy.lux.Engine.ManagementClasses.AssetManagements.BackupGeneratorManagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.ManagementClasses.AssetManagements.I_AssetManagement;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "type")
public interface I_BackupGeneratorManagement extends I_AssetManagement {
    // Get the subManagementInterface type
    default Class<? extends I_AssetManagement> getAssetManagementInterfaceType() {
        return I_BackupGeneratorManagement.class;
    }

    // Manage backup generator
    void manageBackupGenerator(J_TimeVariables timeVariables);
}
