package energy.lux.Engine.ManagementClasses.ChargingManagements;

import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.ManagementClasses.I_AssetManagement;

import energy.lux.Engine.OptionLists.OL_ChargingAttitude;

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
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_ChargingManagement extends I_AssetManagement {
    public OL_ChargingAttitude getCurrentChargingType();

    public void setV2GActive(boolean activateV2G);

    public boolean getV2GActive();

    // Get the subManagementInterface type
    default Class<? extends I_AssetManagement> getAssetManagementInterfaceType() {
        return I_ChargingManagement.class;
    }

    void manageCharging(J_ChargePoint chargePoint, J_TimeVariables timeVariables);
}
