package energy.lux.model;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import java.util.*;

public class A_SubTenant extends Actor {
    public ZLink connections = new ZLink();
    public ZLink l_mainTenant = new ZLink();
    public String p_mainTenantID;
    public GridConnection p_connectedGridConnection;
    public J_Address p_address;
    public ArrayList<Object> c_GISBuildings = new ArrayList<>();
    // ---- AdditionalClassCode ----
    // ---- Functions ----
}
