package energy.lux.uiservices;

import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.inputs.GridConnectionFilters;

public final class CustomCoop {

    // Temporary placeholder for custom coop actor id
    public static final String ACTOR_ID = "Custom Coop for filtered GC list";

    private CustomCoop() {
    }

    /**
     * Is this custom coop an energy hub's, rather than a selection's (a committed map filter or a selected building)?
     *
     * A hub takes the loader's {@code EnergyHub *} solar, wind and battery connections into its coop. A selection holds
     * only what the user selected, so it never has them. That is the difference, and it is read off the coop rather
     * than remembered.
     *
     * It matters because only a hub shortens the slider rail: a selection is a way of looking at the model, so it keeps
     * every page.
     */
    public static boolean isEnergyHub(EnergyCoop coop) {
        for (GridConnection member : coop.f_getMemberGridConnectionsCollectionPointer()) {
            String id = member.p_gridConnectionID;
            if (GridConnectionFilters.EHUB_SOLAR_SLIDER_GC_ID.equals(id)
                    || GridConnectionFilters.EHUB_WIND_SLIDER_GC_ID.equals(id)
                    || GridConnectionFilters.EHUB_BATTERY_SLIDER_GC_ID.equals(id)) {
                return true;
            }
        }
        return false;
    }
}
