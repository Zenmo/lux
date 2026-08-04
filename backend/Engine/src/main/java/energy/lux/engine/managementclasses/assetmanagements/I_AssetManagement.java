package energy.lux.engine.managementclasses.assetmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.I_StoreStatesAndReset;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;

// This class contains all asset management classes are required to have.
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_AssetManagement extends I_StoreStatesAndReset {
    // Get the AssetManagementInterface type (I_ChargingManagement.class, I_Heatingmanagement.class,
    // etc.)
    Class<? extends I_AssetManagement> getAssetManagementInterfaceType();
}
