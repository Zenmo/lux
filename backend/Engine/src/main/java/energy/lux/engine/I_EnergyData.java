package energy.lux.engine;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.optionlists.OL_ResultScope;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public interface I_EnergyData {
    J_RapidRunData getRapidRunData();

    J_LiveData getLiveData();

    J_RapidRunData getPreviousRapidRunData();

    OL_ResultScope getScope();
}
