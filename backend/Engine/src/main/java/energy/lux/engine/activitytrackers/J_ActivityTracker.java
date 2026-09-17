package energy.lux.engine.activitytrackers;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.*;

/**
 * J_ActivityTracker
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "type")
public abstract class J_ActivityTracker implements I_StoreStatesAndReset {
    public int eventIndex = 0;
    protected int eventIndexStored = 0;

    /**
     * Default constructor
     */
    public J_ActivityTracker() {
    }

    public void storeStatesAndReset() {
        eventIndexStored = eventIndex;
        eventIndex = 0;
    }

    public void restoreStates() {
        eventIndex = eventIndexStored;
    }
}
