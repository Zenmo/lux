package energy.lux.Engine;

import energy.lux.Engine.DataClasses.J_TimeParameters;

import energy.lux.Engine.EnergyAssets.J_EA;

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
public interface I_AssetOwner {
    void f_connectToJ_EA(J_EA ea, J_TimeParameters timeParameters);

    void f_removeTheJ_EA(J_EA ea);

    boolean f_isActive();
}
