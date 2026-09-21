package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;

/**
 * An energy hub, as the sliders see it: WHICH connections its tabs address, and which collective assets it
 * may build on.
 *
 * <p>The hub serves NO inputs of its own, which is why it is not a category of {@link InputCatalog}. Its
 * configurator controls (start a hub, add a non-firm ATO, remove the contracts) live in
 * {@code CapacitySharingCatalog}; what this class produces is a LIST OF CONNECTION IDS that makes the
 * catalogue's ELECTRICITY, HEAT and MOBILITY tabs answer about the hub's members instead of the whole
 * model. That is exactly the shape the source has — {@code UI_EnergyHub} embeds a second {@code UI_Tabs}
 * and initialises it with the hub's coop:
 *
 * <pre>{@code
 * uI_Tabs.f_initializeUI_Tabs(v_energyHubCoop.f_getMemberGridConnectionsCollectionPointer(),
 *                             new ArrayList<>(), c_sliderEAGCs);
 * }</pre>
 *
 * <p>{@code c_sliderEAGCs} in that call is what {@link #collectiveAssetIds()} reproduces: the hub's own
 * solar, wind and battery connections, which {@code f_addSliderEAGridConnections} resolves and then ADDS
 * to the coop so the dashboard's results count whatever the collective sliders build. A member that is
 * already a slider connection wins; otherwise the loader's named {@code EnergyHub *} asset is used
 * ({@code energy.lux.loader.SliderGCBuilder}, which only creates those for a dataset with more than one
 * company building — a project without them simply gets no collective sliders).
 *
 * <p><b>This object holds ids, not connections</b>, like the list it hands out and the
 * {@link InputCatalog} the sliders come from: a dataset produces many {@link EnergyModel} instances over a
 * session, and a hub has to mean the same thing in each of them. Only {@link #configure} touches a model,
 * to check that the ids are real before a hub is made of them.
 */
public final class EnergyHubInputs {

    /**
     * The three named 0-capacity connections the loader prepends for the energy hub. Their main-screen
     * counterparts are {@code GridConnectionScopes.MAIN_*_SLIDER_GC_ID}. The loader only creates these for
     * a dataset with more than one company building, so a project without them simply serves the hub no
     * collective sliders — the presence gates in {@link ElectricityInputs} already cover that.
     */
    public static final String EHUB_SOLAR_SLIDER_GC_ID = "EnergyHub solarfarm slider";
    public static final String EHUB_WIND_SLIDER_GC_ID = "EnergyHub windfarm slider";
    public static final String EHUB_BATTERY_SLIDER_GC_ID = "EnergyHub battery slider";

    private final List<String> memberIds;
    private final List<String> collectiveRoleIds;
    private final List<String> collectiveAssetIds;

    private EnergyHubInputs(List<String> memberIds, List<String> collectiveRoleIds, List<String> collectiveAssetIds) {
        this.memberIds = memberIds;
        this.collectiveRoleIds = collectiveRoleIds;
        this.collectiveAssetIds = collectiveAssetIds;
    }

    /**
     * Resolve a hub from the ids a user picked on the map.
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
        List<String> roles = new ArrayList<>();
        addRole(roles, memberSliderGc(all, members, OL_AssetFlowCategories.pvProductionElectric_kW),
                known, EHUB_SOLAR_SLIDER_GC_ID);
        addRole(roles, memberSliderGc(all, members, OL_AssetFlowCategories.windProductionElectric_kW),
                known, EHUB_WIND_SLIDER_GC_ID);
        addRole(roles, memberSliderBattery(all, members), known, EHUB_BATTERY_SLIDER_GC_ID);
        // Only the roles that are not already members: those the coop holds anyway.
        List<String> collectiveAssets = new ArrayList<>();
        for (String id : roles) {
            if (!members.contains(id)) {
                collectiveAssets.add(id);
            }
        }
        return new EnergyHubInputs(List.copyOf(members), List.copyOf(roles), List.copyOf(collectiveAssets));
    }

    /**
     * The connections the user picked.
     */
    public List<String> memberIds() {
        return this.memberIds;
    }

    /**
     * The hub's collective solar/wind/battery connections — the ones the {@code el_collective} sliders drive.
     * Empty when the dataset carries none, and without a role a MEMBER is already filling.
     */
    public List<String> collectiveAssetIds() {
        return this.collectiveAssetIds;
    }

    /**
     * WHAT THE HUB'S SLIDERS ADDRESS: its collective connections first, then its members.
     *
     * <p>The order is the contract {@link GridConnectionScopes} states and
     * {@link GridConnectionFilters#sliderSolarFarm} relies on — the hub's "Zon op land" has to find the
     * hub's own solar connection and not the area's, and putting the hub's in front is what says so.
     *
     * <p>Unlike {@link #coopIds}, this list is NOT filtered to active connections: a collective connection
     * sits paused at 0 capacity precisely until its slider builds something on it, so leaving it out would
     * leave the slider nothing to drive.
     */
    public List<String> sliderConnectionIds() {
        return GridConnectionScopes.withCollectiveFirst(union(this.collectiveRoleIds, this.memberIds),
                this.collectiveRoleIds);
    }

    /**
     * Members PLUS collective assets: what the hub's RESULTS aggregate over.
     *
     * <p>{@code f_addSliderEAGridConnections} ends with
     * {@code v_energyHubCoop.f_addMemberGCs(c_sliderEAGCs, …)} — without it a solar farm the hub's own slider
     * just built would produce outside the picture the hub is showing.
     *
     * <p>ACTIVE connections only, which is why this takes the model. A collective connection sits PAUSED until
     * its slider is moved above zero, and a coop read looks its members up among the active ones — listing a
     * paused one would answer the whole hub with "unknown gridConnection" instead of results. It joins the
     * list the moment the slider builds something.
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

    /** The member that took the role, else the loader's named asset if this model carries it, else nothing. */
    private static void addRole(List<String> roles, String memberRole, Set<String> known, String loaderAssetId) {
        if (memberRole != null) {
            roles.add(memberRole);
        } else if (known.contains(loaderAssetId)) {
            roles.add(loaderAssetId);
        }
    }

    private static List<String> union(List<String> first, List<String> second) {
        Set<String> out = new LinkedHashSet<>(first);
        out.addAll(second);
        return new ArrayList<>(out);
    }
}
