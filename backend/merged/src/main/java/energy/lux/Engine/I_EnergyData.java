package energy.lux.Engine;

import energy.lux.Engine.DataClasses.J_LiveData;
import energy.lux.Engine.DataClasses.J_RapidRunData;

import energy.lux.Engine.OptionLists.OL_ResultScope;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public interface I_EnergyData {
    J_RapidRunData getRapidRunData();

    J_LiveData getLiveData();

    J_RapidRunData getPreviousRapidRunData();

    OL_ResultScope getScope();
}
