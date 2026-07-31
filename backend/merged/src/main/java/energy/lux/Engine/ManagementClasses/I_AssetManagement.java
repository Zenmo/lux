package energy.lux.Engine.ManagementClasses;

import energy.lux.Engine.I_StoreStatesAndReset;
import energy.lux.Engine.ManagementClasses.ChargingManagements.I_ChargingManagement;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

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
