package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;

/**
 * An energy hub: the connections a user picked, the collective assets that come with them, and the
 * {@link EnergyCoop} the engine holds them in.
 *
 * <p>A hub serves no sliders of its own — it is a narrower set of connections for the ones the dashboard
 * already has, which is what the source does: {@code UI_EnergyHub} embeds a {@code UI_Tabs} and hands it
 * the hub's coop where the main screen hands it the model.
 *
 * <p>The coop's members are the picked connections PLUS the loader's {@code EnergyHub *} solar, wind and
 * battery connections ({@code f_addSliderEAGridConnections} ends with {@code f_addMemberGCs}). Without
 * them, a solar farm the hub's own slider just built would produce outside the picture the hub is showing.
 *
 * <p><b>This class holds an ID, never the coop itself.</b> A coop lives on one {@link EnergyModel}
 * instance, so a reference to one can go stale without saying so. {@link #coopOn} looks it up by
 * {@code p_uid} on whatever model it is handed.
 *
 * <p><b>KNOWN GAP:</b> a scenario press deserializes a new model and the coop does not come with it, so
 * {@link #coopOn} answers null afterwards and the hub's id stops resolving until it is configured again.
 * Being fixed separately; {@code EnergyHubCoopLifetimeTest} holds the disabled tests that specify it.
 */
public final class EnergyHubInputs {

    private final List<String> memberIds;
    private final List<String> collectiveAssetIds;
    /** The {@code p_uid} of this hub's coop — an id to look up with, not a reference that can go stale. */
    private String coopId;

    private EnergyHubInputs(List<String> memberIds, List<String> collectiveAssetIds) {
        this.memberIds = memberIds;
        this.collectiveAssetIds = collectiveAssetIds;
    }

    /**
     * Build a hub from the ids a user picked on the map, and put its coop on the model.
     *
     * <p>A hub is about businesses. It may hold any kind of connection except a house, it needs at least
     * two of them, and at least one of those must be a company. The interface already applies these rules
     * while the user is selecting. They are applied again here because a request can arrive without the
     * interface, and this is the only place every path goes through.
     *
     * @throws IllegalArgumentException if an id is not a connection of this model, if any id is a house,
     *     if fewer than two connections are left, or if none of them is a company
     */
    public static EnergyHubInputs configure(EnergyModel em, Collection<String> requestedIds) {
        List<GridConnection> all = em.f_getAllGridConnections();
        Map<String, GridConnection> byId = new LinkedHashMap<>();
        for (GridConnection gc : all) {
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

        EnergyHubInputs hub = new EnergyHubInputs(List.copyOf(members), List.copyOf(assets));
        hub.addCoopTo(em);
        return hub;
    }

    /**
     * The id the interface holds this hub by, and sends back on {@code GET /catalog?coop=…} and
     * {@code POST /values}. Null once the hub has been taken down.
     */
    public String coopId() {
        return this.coopId;
    }

    /**
     * The connections the user picked, by {@code p_gridConnectionID} — what the map highlights.
     */
    public List<String> memberIds() {
        return this.memberIds;
    }

    /**
     * The hub's collective solar/wind/battery connections — the ones the {@code el_collective} sliders
     * drive. Empty when the dataset carries none, and without a role a MEMBER is already filling.
     */
    public List<String> collectiveAssetIds() {
        return this.collectiveAssetIds;
    }

    /**
     * This hub's coop on the model handed in, or {@code null} if that model does not carry it. A LOOKUP,
     * not a stored reference, so nothing here can point at a coop belonging to a replaced model.
     */
    public EnergyCoop coopOn(EnergyModel em) {
        if (this.coopId == null) {
            return null;
        }
        return findFirst(em.pop_energyCoops, c -> this.coopId.equals(c.p_uid));
    }

    /**
     * Take this hub's coop off the model — what closing the hub's tab ends up calling. A coop left standing
     * is one every later {@code f_updateActiveAssetsMetaData} keeps refreshing.
     *
     * <p><b>What the hub's sliders DID to the model stays.</b> A coop is a scope, not a container: the
     * effects wrote to the member connections themselves, so unbinding them ({@code c_parentCoops}) leaves
     * their assets alone. Raise rooftop PV inside a hub, close it, and that PV is still in the area totals.
     *
     * <p>Quiet when there is nothing to remove, since a clear can arrive after a dataset switch.
     */
    public void removeFrom(EnergyModel em) {
        EnergyCoop coop = coopOn(em);
        if (coop == null) {
            this.coopId = null;
            return;
        }
        em.f_removeEnergyCoop(coop, em.p_timeParameters, em.p_timeVariables);
        em.c_actors.remove(coop);
        this.coopId = null;
    }

    /**
     * Put this hub's coop on the model.
     *
     * <p>The coop is made from the connections the user selected. The hub's own solar, wind and battery
     * connections are added afterwards, in a second step. The source does it in that order as well:
     * {@code f_addSliderEAGridConnections} ends with {@code v_energyHubCoop.f_addMemberGCs(c_sliderEAGCs)},
     * so the coop already exists by the time those connections join it.
     */
    private void addCoopTo(EnergyModel em) {
        ArrayList<GridConnection> selected = new ArrayList<>();
        ArrayList<GridConnection> sliderConnections = new ArrayList<>();
        for (GridConnection gc : em.f_getAllGridConnections()) {
            if (this.memberIds.contains(gc.p_gridConnectionID)) {
                selected.add(gc);
            } else if (this.collectiveAssetIds.contains(gc.p_gridConnectionID)) {
                sliderConnections.add(gc);
            }
        }
        EnergyCoop coop = em.f_addEnergyCoop(selected, em.p_timeParameters);
        if (!sliderConnections.isEmpty()) {
            coop.f_addMemberGCs(sliderConnections, em.p_timeParameters);
        }
        this.coopId = coop.p_uid;
    }

    /**
     * Members PLUS collective assets, by {@code p_gridConnectionID}: what the hub's RESULTS aggregate over.
     *
     * <p>ACTIVE only, which is why this takes the model. A collective connection sits PAUSED until its
     * slider is moved above zero, and a coop read looks members up among the active ones — listing a
     * paused one would answer the whole hub with "unknown gridConnection" instead of results.
     */
    public List<String> coopIds(EnergyModel em) {
        Set<String> live = new LinkedHashSet<>();
        for (GridConnection gc : getActive(em.f_getAllGridConnections())) {
            live.add(gc.p_gridConnectionID);
        }
        List<String> out = new ArrayList<>();
        for (String id : this.memberIds) {
            if (live.contains(id)) {
                out.add(id);
            }
        }
        for (String id : this.collectiveAssetIds) {
            if (live.contains(id)) {
                out.add(id);
            }
        }
        return out;
    }

    /**
     * The loader's named asset, if this model carries it and it is not already a member — a member is in
     * the coop anyway, so adding it again would only duplicate it.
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
