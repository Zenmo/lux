package energy.lux.uiservices.inputs;

import energy.lux.uiservices.CustomCoop;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;

/**
 * The energy hub: how one is built, and what can be read back from it.
 *
 * <p>A hub serves no sliders of its own. It is a narrower set of connections for the sliders the main
 * screen already has. The source does the same thing: {@code UI_EnergyHub} embeds a {@code UI_Tabs} and
 * hands it the hub's coop where the main screen hands it the model.
 *
 * <p>A hub's coop holds the connections the user picked plus the loader's {@code EnergyHub *} solar, wind
 * and battery connections ({@code f_addSliderEAGridConnections} ends with {@code f_addMemberGCs}). Without
 * those, a solar farm the hub's own slider just built would produce outside the picture the hub shows.
 *
 * <p><b>This class holds nothing.</b> It is made once, when the model is loaded, and is never made again.
 * Every method is told which model to work on and which coop to work with. The coop id lives on the
 * session, next to the one for a committed map filter, because that is the thing that comes and goes as a
 * user builds and closes hubs.
 *
 * <p>Nothing here keeps a copy of the membership. The coop is where the membership really lives, so a
 * second copy could only ever disagree with it. Anything that wants to know which connections a hub covers
 * asks the coop.
 *
 * <p>A scenario press replaces the model, and the coop has to be put back on the new one. That work is
 * being done separately. {@code EnergyHubCoopLifetimeTest} holds the disabled tests for it.
 */
public final class EnergyHubInputs {

    /**
     * Build a hub's coop from the ids a user picked on the map, and put it on the model.
     *
     * <p>A hub is about businesses. It may hold any kind of connection except a house, it needs at least
     * two of them, and at least one of those must be a company. The interface already applies these rules
     * while the user is selecting. They are applied again here because a request can arrive without the
     * interface, and this is the only place every path goes through.
     *
     * @return the {@code p_uid} of the new coop, which is how everything else names this hub
     * @throws IllegalArgumentException if an id is not a connection of this model, if any id is a house,
     *     if fewer than two connections are left, or if none of them is a company
     */
    public String configure(EnergyModel em, Collection<String> requestedIds) {
        Map<String, GridConnection> byId = new LinkedHashMap<>();
        for (GridConnection gc : em.f_getAllGridConnections()) {
            byId.put(gc.p_gridConnectionID, gc);
        }
        List<String> members = new ArrayList<>();
        int companies = 0;
        for (String id : new LinkedHashSet<>(requestedIds)) {
            GridConnection gc = byId.get(id);
            if (gc == null) {
                throw new IllegalArgumentException("unknown gridConnection: " + id);
            }
            if (gc instanceof GCHouse) {
                throw new IllegalArgumentException("a house cannot be part of an energy hub: " + id);
            }
            if (gc instanceof GCUtility) {
                companies++;
            }
            members.add(id);
        }
        if (members.size() < 2) {
            throw new IllegalArgumentException("an energy hub needs at least 2 grid connections, got "
                    + members.size());
        }
        if (companies == 0) {
            throw new IllegalArgumentException("an energy hub needs at least 1 company");
        }
        // f_addSliderEAGridConnections: the hub takes in the loader's named collective connections, so its
        // own solar, wind and battery slider each have something to build on inside the hub's own picture.
        List<String> assets = new ArrayList<>();
        addAsset(assets, byId.keySet(), EHUB_SOLAR_SLIDER_GC_ID, members);
        addAsset(assets, byId.keySet(), EHUB_WIND_SLIDER_GC_ID, members);
        addAsset(assets, byId.keySet(), EHUB_BATTERY_SLIDER_GC_ID, members);

        // The coop is made from the connections the user selected. The hub's own solar, wind and battery
        // connections are added afterwards, in a second step. The source does it in that order as well:
        // f_addSliderEAGridConnections ends with v_energyHubCoop.f_addMemberGCs(c_sliderEAGCs), so the coop
        // already exists by the time those connections join it.
        ArrayList<GridConnection> selected = new ArrayList<>();
        for (String id : members) {
            selected.add(byId.get(id));
        }
        ArrayList<GridConnection> sliderConnections = new ArrayList<>();
        for (String id : assets) {
            sliderConnections.add(byId.get(id));
        }
        EnergyCoop coop = em.f_addEnergyCoop(selected, em.p_timeParameters, CustomCoop.ACTOR_ID);
        if (!sliderConnections.isEmpty()) {
            coop.f_addMemberGCs(sliderConnections, em.p_timeParameters);
        }
        return coop.p_uid;
    }

    /**
     * The coop this id names on the model handed in, or {@code null} if that model does not carry it.
     *
     * <p>A lookup, not a stored reference, so nothing can point at a coop belonging to a model that has been
     * replaced. This is the one place a coop is found by its id. Static, because the callers that need it do
     * not all hold a hub.
     */
    public static EnergyCoop getCoopByUid(EnergyModel em, String coopId) {
        if (coopId == null) {
            return null;
        }
        return findFirst(em.pop_energyCoops, c -> coopId.equals(c.p_uid));
    }

    /**
     * The loader's named asset, if this model carries it and it is not already a member. A member is in the
     * coop anyway, so adding it again would only duplicate it.
     */
    private static void addAsset(
            List<String> assets,
            Collection<String> known,
            String loaderAssetId,
            List<String> memberIds
    ) {
        if (known.contains(loaderAssetId) && !memberIds.contains(loaderAssetId)) {
            assets.add(loaderAssetId);
        }
    }
}
