package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * WHICH grid connections a set of sliders addresses.
 *
 * <p>The main screen's sliders address the whole model; the energy-hub dashboard's address only the hub's
 * members. In the source that difference is the only one between the two screens: {@code UI_EnergyHub} embeds
 * its own {@code UI_Tabs} and initialises it with the hub's coop instead of the model
 * ({@code f_initializeEnergyHubTabs}), and every tab then reads its connections back through
 * {@code uI_Tabs.f_getActiveSliderGridConnections_houses()} and friends. Those getters are what this class is:
 * one place that says which connections the sliders reach, so {@link ElectricityInputs}, {@link HeatInputs} and
 * {@link MobilityInputs} can be built for either screen without knowing which one they are serving.
 *
 * <p><b>The collective sliders are the exception that needs naming.</b> "Zon op land", "Wind op land" and
 * "Buurtbatterij capaciteit" do not spread over a collection — they set the capacity of ONE synthetic
 * 0-capacity connection the loader prepends ({@code SliderGCBuilder}). There is a set for the main screen and a
 * separate set for the hub, so that moving the hub's solar slider builds a solar farm inside the hub rather
 * than in the area at large. Which set a scope uses is the only branch in here.
 *
 * <p>A scope belongs to the model it was built from, like the {@link InputCatalog} that holds it: it captures
 * the populations at construction, so a model swap needs a new scope.
 */
public final class SliderScope {
    /**
     * The three named 0-capacity connections the loader prepends for the MAIN screen's collective sliders.
     */
    public static final String MAIN_SOLAR_SLIDER_GC_ID = "Main solarfarm slider";
    public static final String MAIN_WIND_SLIDER_GC_ID = "Main windfarm slider";
    public static final String MAIN_BATTERY_SLIDER_GC_ID = "Main battery slider";
    /**
     * ...and the three it prepends for the energy hub. The loader only creates these when the dataset has more
     * than one company building, so a project without them simply serves the hub no collective sliders — the
     * null guards in {@link ElectricityInputs} already cover that.
     */
    public static final String EHUB_SOLAR_SLIDER_GC_ID = "EnergyHub solarfarm slider";
    public static final String EHUB_WIND_SLIDER_GC_ID = "EnergyHub windfarm slider";
    public static final String EHUB_BATTERY_SLIDER_GC_ID = "EnergyHub battery slider";
    private final EnergyModel energyModel;
    private final List<GCHouse> houses;
    private final List<GCUtility> utilityConnections;
    private final List<GCPublicCharger> publicChargers;
    private final List<GCEnergyProduction> productionSites;
    private final List<GCGridBattery> gridBatteries;
    private final String solarSliderGcId;
    private final String windSliderGcId;
    private final String batterySliderGcId;

    private SliderScope(
            EnergyModel energyModel,
            List<GCHouse> houses,
            List<GCUtility> utilityConnections,
            List<GCPublicCharger> publicChargers,
            List<GCEnergyProduction> productionSites,
            List<GCGridBattery> gridBatteries,
            String solarSliderGcId,
            String windSliderGcId,
            String batterySliderGcId
    ) {
        this.energyModel = energyModel;
        this.houses = houses;
        this.utilityConnections = utilityConnections;
        this.publicChargers = publicChargers;
        this.productionSites = productionSites;
        this.gridBatteries = gridBatteries;
        this.solarSliderGcId = solarSliderGcId;
        this.windSliderGcId = windSliderGcId;
        this.batterySliderGcId = batterySliderGcId;
    }

    /**
     * Every connection in the model — what the main screen's sliders address.
     *
     * <p>THE MODEL'S OWN LISTS, not copies. {@link #productionSites()} and {@link #gridBatteries()} are read
     * again every time a collective slider reports its floor, and the model grows while the app runs: a solar
     * park a user draws on the map ({@code CustomGcService}) has to raise "Zon op land"'s floor the moment it
     * exists. Snapshotting here would freeze that floor at whatever the dataset loaded with.
     */
    public static SliderScope wholeModel(EnergyModel em) {
        return new SliderScope(
                em,
                em.Houses,
                em.UtilityConnections,
                em.PublicChargers,
                em.EnergyProductionSites,
                em.GridBatteries,
                MAIN_SOLAR_SLIDER_GC_ID,
                MAIN_WIND_SLIDER_GC_ID,
                MAIN_BATTERY_SLIDER_GC_ID
        );
    }

    /**
     * Only the named connections, with the loader's {@code EnergyHub *} assets as the collective ones — what
     * an energy hub's sliders address when none of its members brings a slider connection of its own.
     */
    public static SliderScope ofConnections(EnergyModel em, Collection<String> gridConnectionIds) {
        return ofConnections(
                em,
                gridConnectionIds,
                EHUB_SOLAR_SLIDER_GC_ID,
                EHUB_WIND_SLIDER_GC_ID,
                EHUB_BATTERY_SLIDER_GC_ID
        );
    }

    /**
     * As above, with the collective connections named explicitly — {@code f_addSliderEAGridConnections} lets a
     * MEMBER that is itself a slider connection take that role, and only falls back to the loader's named
     * asset. Ids the model does not carry are ignored rather than refused: {@link EnergyHubInputs} checks the
     * hub's membership before it gets here, and a scope is not the place to decide what a valid hub is.
     *
     * <p>Unlike {@link #wholeModel}, these ARE snapshots, and deliberately: a hub is a fixed set of
     * connections a user picked. An asset drawn on the map afterwards belongs to the area, not to the hub,
     * until the hub is put together again — which the interface does after every recompute.
     */
    public static SliderScope ofConnections(
            EnergyModel em,
            Collection<String> gridConnectionIds,
            String solarSliderGcId,
            String windSliderGcId,
            String batterySliderGcId
    ) {
        Set<String> ids = new LinkedHashSet<>(gridConnectionIds);
        List<GCHouse> houses = new ArrayList<>();
        for (GCHouse gc : em.Houses) {
            if (ids.contains(gc.p_gridConnectionID)) {
                houses.add(gc);
            }
        }
        List<GCUtility> utilityConnections = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) {
            if (ids.contains(gc.p_gridConnectionID)) {
                utilityConnections.add(gc);
            }
        }
        List<GCPublicCharger> publicChargers = new ArrayList<>();
        for (GCPublicCharger gc : em.PublicChargers) {
            if (ids.contains(gc.p_gridConnectionID)) {
                publicChargers.add(gc);
            }
        }
        List<GCEnergyProduction> productionSites = new ArrayList<>();
        for (GCEnergyProduction gc : em.EnergyProductionSites) {
            if (ids.contains(gc.p_gridConnectionID)) {
                productionSites.add(gc);
            }
        }
        List<GCGridBattery> gridBatteries = new ArrayList<>();
        for (GCGridBattery gc : em.GridBatteries) {
            if (ids.contains(gc.p_gridConnectionID)) {
                gridBatteries.add(gc);
            }
        }
        return new SliderScope(
                em,
                houses,
                utilityConnections,
                publicChargers,
                productionSites,
                gridBatteries,
                solarSliderGcId,
                windSliderGcId,
                batterySliderGcId
        );
    }

    /**
     * {@code f_getAllSliderGridConnections_houses} — every house in scope, active or not.
     */
    public List<GCHouse> houses() {
        return this.houses;
    }

    /**
     * {@code f_getAllSliderGridConnections_utilities} — every company connection in scope, active or not.
     */
    public List<GCUtility> utilityConnections() {
        return this.utilityConnections;
    }

    /**
     * {@code f_getAllSliderGridConnections_chargers} — the whole charger pool in scope, active and paused.
     */
    public List<GCPublicCharger> publicChargers() {
        return this.publicChargers;
    }

    /**
     * {@code f_getAllSliderGridConnections_production} — what the collective solar and wind sliders count as
     * ALREADY STANDING before they add anything.
     */
    public List<GCEnergyProduction> productionSites() {
        return this.productionSites;
    }

    /**
     * {@code f_getAllSliderGridConnections_gridBatteries}, the same role for the battery slider.
     */
    public List<GCGridBattery> gridBatteries() {
        return this.gridBatteries;
    }

    /**
     * {@code f_getActiveSliderGridConnections_houses}.
     */
    public List<GCHouse> activeHouses() {
        List<GCHouse> out = new ArrayList<>();
        for (GCHouse gc : this.houses) {
            if (gc.f_isActive()) {
                out.add(gc);
            }
        }
        return out;
    }

    /**
     * {@code f_getActiveSliderGridConnections_utilities}, kept typed for the ordered PV collection.
     */
    public List<GCUtility> activeUtilityConnections() {
        List<GCUtility> out = new ArrayList<>();
        for (GCUtility gc : this.utilityConnections) {
            if (gc.v_isActive) {
                out.add(gc);
            }
        }
        return out;
    }

    /**
     * The same set as {@link #activeUtilityConnections()}, as the base type most effects take.
     */
    public List<GridConnection> activeCompanies() {
        return new ArrayList<>(activeUtilityConnections());
    }

    /**
     * The collective solar/wind/battery connection this scope's sliders drive, or {@code null} when the
     * dataset does not carry it. The lookup goes through the PAUSED list first, as it always has: a slider
     * connection sits there until its slider is moved above zero.
     */
    public GridConnection solarSliderConnection() {
        return findById(this.solarSliderGcId);
    }

    public GridConnection windSliderConnection() {
        return findById(this.windSliderGcId);
    }

    public GridConnection batterySliderConnection() {
        return findById(this.batterySliderGcId);
    }

    /**
     * The ids of this scope's collective connections, whether or not the dataset carries them.
     */
    public List<String> collectiveSliderGcIds() {
        return List.of(this.solarSliderGcId, this.windSliderGcId, this.batterySliderGcId);
    }

    private GridConnection findById(String id) {
        for (GridConnection gc : this.energyModel.c_pausedGridConnections) {
            if (id.equals(gc.p_gridConnectionID)) {
                return gc;
            }
        }
        for (GridConnection gc : this.energyModel.c_gridConnections) {
            if (id.equals(gc.p_gridConnectionID)) {
                return gc;
            }
        }
        return null;
    }
}
