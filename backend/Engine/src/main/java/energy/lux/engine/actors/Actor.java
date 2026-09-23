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
    /**
     * A unique identity per actor, the way {@code GridConnection.p_uid} is one per connection.
     *
     * <p>{@code p_actorID} is a NAME, not an identity: it comes from the dataset for the actors the loader
     * builds, {@code EnergyModel.f_addEnergyCoop} gives every coop it makes the same one, and
     * {@code ConnectionOwner} looks suppliers and grid operators up by it. So anything that needs to name
     * ONE actor — the interface pointing at the coop behind an energy hub or a map filter, say — names it
     * by this.
     */
    public final String p_uid = java.util.UUID.randomUUID().toString();
    public String p_actorID;
    public OL_ActorType p_actorType;
    public String p_actorGroup;
    public String p_actorSubgroup;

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
