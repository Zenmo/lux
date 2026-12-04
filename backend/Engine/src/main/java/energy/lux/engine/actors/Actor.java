package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;

public class Actor extends Agent {
    public final String p_uid;
    public String p_actorID;
    public String p_actorGroup;

    public Actor() {
        this(java.util.UUID.randomUUID().toString());
    }

    /** An actor that takes the place of an earlier one is made with that one's id. */
    public Actor(String uid) {
        this.p_uid = uid;
    }

    // ---- AdditionalClassCode ----
    // ---- Functions ----
}
