package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;

/**
 * An energy hub: the connections a user picked, the collective assets that come with them, and the
 * {@link EnergyCoop} the engine holds them in.
 *
 * <p>The hub serves no inputs of its own, which is why it is not a category of {@link InputCatalog}. What
 * it produces is a COOP, and the id of that coop is what the dashboard's sliders are then scoped by —
 * see {@link InputCatalog#applyValue}. That is exactly the shape the source has —
 * {@code UI_EnergyHub} embeds a second {@code UI_Tabs} and initialises it with the hub's coop:
 *
 * <pre>{@code
 * uI_Tabs.f_initializeUI_Tabs(v_energyHubCoop.f_getMemberGridConnectionsCollectionPointer(),
 *                             new ArrayList<>(), c_sliderEAGCs);
 * }</pre>
 *
 * <p>The coop's members are the picked connections PLUS the hub's own solar, wind and battery connections:
 * {@code f_addSliderEAGridConnections} resolves those and ends with
 * {@code v_energyHubCoop.f_addMemberGCs(c_sliderEAGCs, …)}, without which a solar farm the hub's own slider
 * just built would produce outside the picture the hub is showing — and the collective sliders would have
 * nothing of their own to drive. A member that is already a slider connection takes the role; otherwise the
 * loader's named {@code EnergyHub *} asset does ({@code energy.lux.loader.SliderGCBuilder}).
 *
 * <p><b>What this class holds is an ID, never the coop itself.</b> A coop lives on one {@link EnergyModel}
 * instance, so a reference to one is a reference that can go stale without saying so. {@link #coopOn} looks
 * it up by {@code p_uid} on whatever model it is handed, which is the same thing {@code InputCatalog} does
 * to resolve a scope and the same thing the results path does.
 *
 * <p><b>KNOWN GAP.</b> A scenario press deserializes a new model and the coop does NOT come with it, so
 * {@link #coopOn} answers null afterwards and the hub's id stops resolving until it is configured again.
 * Rebuilding it, and keeping one id across that rebuild, are being handled separately; the tests that pin
 * them are disabled and named in {@code EnergyHubCoopLifetimeTest}.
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
     * Resolve a hub from the ids a user picked on the map, and put its coop on the model.
     *
     * @throws IllegalArgumentException if an id is not a connection of this model, or fewer than two are left
     *     — the same floor {@code SimulationSession.getCoop} enforces, and the same one the selection screen
     *     already applies before it sends anything.
     */
    public static EnergyHubInputs configure(EnergyModel em, Collection<String> requestedIds) {
        List<GridConnection> all = em.f_getAllGridConnections();
        Set<String> known = new LinkedHashSet<>();
        for (GridConnection gc : all) {
            known.add(gc.p_gridConnectionID);
        }
        List<String> members = new ArrayList<>();
        for (String id : new LinkedHashSet<>(requestedIds)) {
            if (!known.contains(id)) {
                throw new IllegalArgumentException("unknown gridConnection: " + id);
            }
            members.add(id);
        }
        if (members.size() < 2) {
            throw new IllegalArgumentException("an energy hub needs at least 2 grid connections, got "
                    + members.size());
        }
        // f_addSliderEAGridConnections: a member that is itself a slider connection takes the role, else the
        // loader's named asset, else nothing at all for that slider.
        List<String> assets = new ArrayList<>();
        addAsset(assets, memberSliderGc(all, members, OL_AssetFlowCategories.pvProductionElectric_kW),
                known, EHUB_SOLAR_SLIDER_GC_ID, members);
        addAsset(assets, memberSliderGc(all, members, OL_AssetFlowCategories.windProductionElectric_kW),
                known, EHUB_WIND_SLIDER_GC_ID, members);
        addAsset(assets, memberSliderBattery(all, members), known, EHUB_BATTERY_SLIDER_GC_ID, members);

        EnergyHubInputs hub = new EnergyHubInputs(List.copyOf(members), List.copyOf(assets));
        hub.addCoopTo(em);
        return hub;
    }

    /**
     * The id the interface holds this hub by, and sends back on {@code GET /catalog?coop=…} and
     * {@code POST /values}. Null before the hub has a coop, and again once it has been taken down.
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
     * This hub's coop on the model handed in, or {@code null} if that model does not carry it.
     *
     * <p>A LOOKUP, not a reference: {@code p_uid} is the identity and {@code pop_energyCoops} is where the
     * answer lives, so nothing here can point at a coop belonging to a model that has been replaced.
     */
    public EnergyCoop coopOn(EnergyModel em) {
        if (this.coopId == null) {
            return null;
        }
        return findFirst(em.pop_energyCoops, c -> this.coopId.equals(c.p_uid));
    }

    /**
     * Take this hub's coop off the model — what the interface closing the hub's tab ends up calling.
     *
     * <p><b>What the hub's sliders DID to the model stays.</b> A coop is a scope, not a container: the
     * effects wrote to the member connections themselves, so unbinding them ({@code c_parentCoops}) leaves
     * their assets exactly as they are. A user who raised rooftop PV inside a hub and then closed it sees
     * that PV in the area totals, which is the point — a hub aims the same sliders at fewer connections, it
     * is not a sandbox.
     *
     * <p>Also drops the coop from {@code c_actors}, which {@code onCreate} fills and nothing reads, so a
     * long session does not accumulate there either. Quiet when there is nothing to remove, because a clear
     * can arrive after a dataset switch already took the model away.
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
     * Put this hub's coop on the model: its members PLUS its collective assets, since both belong to the
     * picture its screens read over.
     */
    private void addCoopTo(EnergyModel em) {
        ArrayList<GridConnection> members = new ArrayList<>();
        for (GridConnection gc : em.f_getAllGridConnections()) {
            if (this.memberIds.contains(gc.p_gridConnectionID)
                    || this.collectiveAssetIds.contains(gc.p_gridConnectionID)) {
                members.add(gc);
            }
        }
        this.coopId = em.f_addEnergyCoop(members, em.p_timeParameters).p_uid;
    }

    /**
     * Members PLUS collective assets, by {@code p_gridConnectionID}: what the hub's RESULTS aggregate over.
     *
     * <p>ACTIVE connections only, which is why this takes the model. A collective connection sits PAUSED
     * until its slider is moved above zero, and a coop read looks its members up among the active ones —
     * listing a paused one would answer the whole hub with "unknown gridConnection" instead of results. It
     * joins the list the moment the slider builds something.
     */
    public List<String> coopIds(EnergyModel em) {
        Set<String> live = new LinkedHashSet<>();
        for (GridConnection gc : active(em.f_getAllGridConnections())) {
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
     * {@code f_addSliderEAGridConnections}, first half: a MEMBER that is itself a slider connection carrying
     * this flow takes the collective role, so a hub built around someone's own solar park drives that park
     * rather than a synthetic one. {@code null} when no member qualifies.
     */
    private static String memberSliderGc(
            List<GridConnection> all,
            List<String> memberIds,
            OL_AssetFlowCategories flow
    ) {
        Set<String> members = new LinkedHashSet<>(memberIds);
        for (GCEnergyProduction gc : energyProductionSites(all)) {
            if (members.contains(gc.p_gridConnectionID)
                    && gc.p_isSliderGC
                    && gc.v_liveAssetsMetaData.activeAssetFlows.contains(flow)) {
                return gc.p_gridConnectionID;
            }
        }
        return null;
    }

    /**
     * The same, for the battery role. A battery connection without an asset cannot carry it.
     */
    private static String memberSliderBattery(List<GridConnection> all, List<String> memberIds) {
        Set<String> members = new LinkedHashSet<>(memberIds);
        for (GCGridBattery gc : gridBatteries(all)) {
            if (members.contains(gc.p_gridConnectionID) && gc.p_isSliderGC && gc.p_batteryAsset != null) {
                return gc.p_gridConnectionID;
            }
        }
        return null;
    }

    /**
     * The member that took the role, else the loader's named asset if this model carries it. Only assets
     * that are not already members: those the coop holds anyway.
     */
    private static void addAsset(
            List<String> assets,
            String memberRole,
            Set<String> known,
            String loaderAssetId,
            List<String> memberIds
    ) {
        if (memberRole != null) {
            return;   // a member fills the role; it is in the coop already
        }
        if (known.contains(loaderAssetId) && !memberIds.contains(loaderAssetId)) {
            assets.add(loaderAssetId);
        }
    }
}
