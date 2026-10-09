package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.optionlists.OL_ActorType;
import java.lang.reflect.*;

public class Actor extends Agent {
    public ZLink connections = new ZLink();
    public final String p_uid;
    public String p_actorID;
    public OL_ActorType p_actorType;
    public String p_actorGroup;
    public String p_actorSubgroup;

    public Actor() {
        this(java.util.UUID.randomUUID().toString());
    }

    /** An actor that takes the place of an earlier one is made with that one's id. */
    public Actor(String uid) {
        this.p_uid = uid;
    }

    // ---- AdditionalClassCode ----
    public static void forceSetOwner(Agent agent, AgentArrayList pop) throws Exception {
        Agent owner = pop.getOwner();
        Field f = Agent.class.getDeclaredField("d");
        f.setAccessible(true);
        f.set(agent, owner);
        Field ff = Agent.class.getDeclaredField("j");
        ff.setAccessible(true);
        ff.set(agent, pop);
        /*Field c = Agent.class.getDeclaredField("c");
    traceln("Field c: %s", c);
    c.setAccessible(true);
    c.toString();*/
    }
    // ---- Functions ----
}
