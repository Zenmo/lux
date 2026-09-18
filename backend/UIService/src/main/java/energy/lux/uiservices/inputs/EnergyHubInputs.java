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
import static energy.lux.uiservices.inputs.GridConnectionGetters.*;

/**
 * The ENERGY HUB part of the {@link InputCatalog}: which connections a configured hub is made of, and which
 * collective assets it may build.
 *
 * <p>The hub serves NO sliders of its own. Its configurator controls (start a hub, add a non-firm ATO, remove
 * the contracts) live in {@code CapacitySharingCatalog}; what this class produces is a {@link SliderScope},
 * which makes the catalogue's ELECTRICITY, HEAT and MOBILITY tabs answer about the hub's members instead of
 * the whole model. That is exactly the shape the source has — {@code UI_EnergyHub} embeds a second
 * {@code UI_Tabs} and initialises it with the hub's coop:
 *
 * <pre>{@code
 * uI_Tabs.f_initializeUI_Tabs(v_energyHubCoop.f_getMemberGridConnectionsCollectionPointer(),
 *                             new ArrayList<>(), c_sliderEAGCs);
 * }</pre>
 *
 * <p>{@code c_sliderEAGCs} in that call is what {@link #collectiveAssetIds()} reproduces: the hub's own solar,
 * wind and battery connections, which {@code f_addSliderEAGridConnections} resolves and then ADDS to the coop
 * so the dashboard's results count whatever the collective sliders build. A member that is already a slider
 * connection wins; otherwise the loader's named {@code EnergyHub *} asset is used
 * ({@code energy.lux.loader.SliderGCBuilder}, which only creates those for a dataset with more than one
 * company building — a project without them simply gets no collective sliders).
 *
 * <p><b>This object holds ids, not connections</b>, like the {@link SliderScope} it hands out and the
 * {@link InputCatalog} that holds it: a dataset produces many {@link EnergyModel} instances over a session,
 * and a hub has to mean the same thing in each of them. Only {@link #configure} touches a model, to check that
 * the ids are real before a hub is made of them.
 */
public final class EnergyHubInputs {
    private final List<String> memberIds;
    private final List<String> collectiveAssetIds;
    private final SliderScope scope;

    private EnergyHubInputs(List<String> memberIds, List<String> collectiveAssetIds, SliderScope scope) {
        this.memberIds = memberIds;
        this.collectiveAssetIds = collectiveAssetIds;
        this.scope = scope;
    }

    /**
     * Resolve a hub from the ids a user picked on the map.
     *
     * @throws IllegalArgumentException if an id is not a connection of this model, or fewer than two are left
     *     — the same floor {@code SimulationSession.getCoop} enforces, and the same one the selection screen
     *     already applies before it sends anything.
     */
    public static EnergyHubInputs configure(EnergyModel em, Collection<String> requestedIds) {
        Set<String> known = new LinkedHashSet<>();
        for (GridConnection gc : getAllGridConnections(em)) {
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
        // Which connections play the collective roles is decided BEFORE the scope, since the scope is what
        // the sliders read them from.
        String solar = memberSliderGc(em, members, OL_AssetFlowCategories.pvProductionElectric_kW);
        String wind = memberSliderGc(em, members, OL_AssetFlowCategories.windProductionElectric_kW);
        String battery = memberSliderBattery(em, members);
        SliderScope scope = SliderScope.ofConnections(
                members,
                solar != null ? solar : SliderScope.EHUB_SOLAR_SLIDER_GC_ID,
                wind != null ? wind : SliderScope.EHUB_WIND_SLIDER_GC_ID,
                battery != null ? battery : SliderScope.EHUB_BATTERY_SLIDER_GC_ID
        );
        // Only the ones the model actually carries, and only the ones that are not already members: those the
        // coop holds anyway.
        List<String> collectiveAssets = new ArrayList<>();
        addAsset(collectiveAssets, scope.solarSliderGc(em), members);
        addAsset(collectiveAssets, scope.windSliderGc(em), members);
        addAsset(collectiveAssets, scope.batterySliderGc(em), members);
        return new EnergyHubInputs(List.copyOf(members), List.copyOf(collectiveAssets), scope);
    }

    /**
     * The connections the user picked.
     */
    public List<String> memberIds() {
        return this.memberIds;
    }

    /**
     * The hub's collective solar/wind/battery connections — the ones the {@code el_collective} sliders drive.
     * Empty when the dataset carries none.
     */
    public List<String> collectiveAssetIds() {
        return this.collectiveAssetIds;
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
        Set<String> active = new LinkedHashSet<>();
        for (GridConnection gc : getActiveGridConnections(em)) {
            active.add(gc.p_gridConnectionID);
        }
        List<String> out = new ArrayList<>();
        for (String id : this.memberIds) {
            if (active.contains(id)) {
                out.add(id);
            }
        }
        for (String id : this.collectiveAssetIds) {
            if (active.contains(id)) {
                out.add(id);
            }
        }
        return out;
    }

    /**
     * What the hub's Electricity/Heat/Mobility tabs address.
     */
    public SliderScope scope() {
        return this.scope;
    }

    /**
     * {@code f_addSliderEAGridConnections}, first half: a MEMBER that is itself a slider connection carrying
     * this flow takes the collective role, so a hub built around someone's own solar park drives that park
     * rather than a synthetic one. {@code null} when no member qualifies.
     */
    private static String memberSliderGc(EnergyModel em, List<String> memberIds, OL_AssetFlowCategories flow) {
        Set<String> members = new LinkedHashSet<>(memberIds);
        for (GCEnergyProduction gc : getAllEnergyProductionSites(em)) {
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
    private static String memberSliderBattery(EnergyModel em, List<String> memberIds) {
        Set<String> members = new LinkedHashSet<>(memberIds);
        for (GCGridBattery gc : getAllGridBatteries(em)) {
            if (members.contains(gc.p_gridConnectionID) && gc.p_isSliderGC && gc.p_batteryAsset != null) {
                return gc.p_gridConnectionID;
            }
        }
        return null;
    }

    private static void addAsset(List<String> out, GridConnection asset, List<String> memberIds) {
        if (asset != null && !memberIds.contains(asset.p_gridConnectionID)) {
            out.add(asset.p_gridConnectionID);
        }
    }
}
