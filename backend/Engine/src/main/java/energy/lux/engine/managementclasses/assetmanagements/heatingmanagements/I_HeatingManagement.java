package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.managementclasses.assetmanagements.I_AssetManagement;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import java.util.*;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "type")
public interface I_HeatingManagement extends I_AssetManagement {
    // Get the subManagementInterface type
    default Class<? extends I_AssetManagement> getAssetManagementInterfaceType() {
        return I_HeatingManagement.class;
    }

    // Manage heating (flex) assets
    void manageHeating(J_TimeVariables timeVariables);

    // Initiliaze throws an exception when the configuration of assets is not a valid combination
    void initializeAssets();

    // Every implementation must have a list of all its valid heating types that it supports
    List<OL_GridConnectionHeatingType> getValidHeatingTypes();

    // Every implementation must choose one type that the current instance is managing
    OL_GridConnectionHeatingType getCurrentHeatingType();

    // Heating preferences
    J_HeatingPreferences getHeatingPreferences();

    void setHeatingPreferences(J_HeatingPreferences heatingPreferences);
}
