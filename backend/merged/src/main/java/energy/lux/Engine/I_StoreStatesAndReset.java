package energy.lux.Engine;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

// This interface contains store states and reset required functions.
// It should be implemented by all classes that should be reset before rapid run,
// and restored back to the live state after the rapid run.
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_StoreStatesAndReset {
    // Store current state of live sim, and reset to initial state for rapid run
    void storeStatesAndReset();

    // Restore state to correct state of live sim after rapid run
    void restoreStates();
}
