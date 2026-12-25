package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;

public class Actor extends Agent {
    public final String uid;
    public String actorID;
    public String actorGroup;

    public Actor() {
        this(java.util.UUID.randomUUID().toString());
    }

    /** An actor that takes the place of an earlier one is made with that one's id. */
    public Actor(String uid) {
        this.uid = uid;
    }

    // ---- AdditionalClassCode ----
    // ---- Functions ----
}
