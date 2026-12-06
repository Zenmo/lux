package energy.lux.engine.optionlists;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * How the measured load of a grid node goes into the model. The measured load is what the connections below the
 * grid node took from the grid minus what they fed back. It is put on a connection of its own below the grid node,
 * the virtual GC, which has no building.
 *
 * <p>Saved scenarios hold these by name. The alias is the name a type had in older saves.
 */
public enum OL_GridNodeProfileLoaderType {
    /** No measured load: every connection below the grid node has its own use and panels. */
    NO_PROFILE,

    /**
     * The measured load as it is, on the virtual GC: what was taken becomes its use, what was fed back becomes its
     * solar production. The connections below have no electricity use or panels of their own.
     */
    @JsonAlias("NET_LOAD")
    NET_LOAD_ON_VIRTUAL_GC,

    /**
     * The use behind the measured load on the virtual GC, together with all panels below the grid node. That use is
     * what was taken plus the estimated solar production that was not fed back. The connections below have no
     * electricity use or panels of their own.
     */
    @JsonAlias("INCLUDE_PV")
    PREPROCESSED_LOAD_ON_VIRTUAL_GC,

    /**
     * The use behind the measured load, worked out the same way, spread over the houses and companies below the
     * grid node in proportion to their usual yearly use. Their panels stay on them. A grid node without houses or
     * companies below it keeps the use on its virtual GC.
     */
    @JsonAlias("EXCLUDE_PV")
    PREPROCESSED_LOAD_DISTRIBUTED_OVER_GCS
}
