package energy.lux.engine;

import com.fasterxml.jackson.annotation.*;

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
