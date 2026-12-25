package energy.lux.engine;

import com.anylogic.engine.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;

/**
 * Synthetic stub (not in source): AnyLogic's agent-to-agent connection link, reduced to an
 * inert container so the extracted agent declarations compile. Measured on this tree, 15 link
 * fields are declared across 12 agent classes ({@code connections}, {@code superConnection},
 * {@code subConnections}, {@code energySupplier}, {@code l_mainTenant}, ...); 7 live call
 * sites invoke {@code connectTo}, with 10 further ones commented out in the export; and
 * <b>0 sites read a link's contents</b> - no {@code get}, {@code size}, {@code iterator},
 * {@code stream} or {@code forEach} anywhere. The link graph is written and never consulted,
 * which is why {@code connectTo} is deliberately a no-op rather than an unimplemented method
 * that throws. Anyone who needs a real link graph has to build one; nothing here is broken.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
@JsonIgnoreType
public class AgentLink extends java.util.ArrayList<Agent> {
    public void connectTo(Object __a) {}
}
