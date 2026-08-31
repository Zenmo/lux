package energy.lux.uiservices.catalog;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import java.util.*;

/**
 * WHICH CONNECTIONS A SLIDER DRIVES — the port of {@code UI_Tabs}' grid-connection pointers.
 *
 * <p><b>The paradigm, and why it is not new.</b> In the AnyLogic source the slider tabs are a REUSABLE agent:
 * {@code UI_Tabs} holds {@code v_activeSliderGridConnections} + {@code v_pausedSliderGridConnections} plus the
 * three collective slider-GCs, and every tab reads its population through
 * {@code f_getActiveSliderGridConnections_houses() / _utilities() / _chargers() / _production() /
 * _gridBatteries()}. The main screen initialises that agent with the whole model
 * ({@code Zero_Interface.f_initializeUI_Tabs(energyModel.f_getGridConnectionsCollectionPointer(), …,
 * f_getMainInterfaceSliderEAGCs())}), and the ENERGY-HUB DASHBOARD initialises a second copy of the SAME agent
 * with the hub's members and the hub's own slider-GCs
 * ({@code UI_EnergyHub.f_initializeEnergyHubTabs → uI_Tabs.f_initializeUI_Tabs(
 * v_energyHubCoop.f_getMemberGridConnectionsCollectionPointer(), new ArrayList<>(), c_sliderEAGCs)}). One set
 * of sliders, two populations.
 *
 * <p>LUX2 had the first half only: {@link SliderCatalog} read {@code em.Houses} / {@code em.UtilityConnections}
 * directly, so "the whole model" was baked into every reader and every effect. This interface is the pointer
 * the source keeps in {@code UI_Tabs}, and {@link SliderCatalog#forScope} is the second {@code UI_Tabs}
 * instance. Nothing about the PHYSICS changes: every {@code SliderEffects.set*} method already ends in an
 * explicit {@code List<...>} of connections, so a scoped catalog hands the same functions a shorter list.
 *
 * <p><b>Presence-gating falls out of this.</b> {@link SliderCatalog#forScope} only adds a household slider when
 * its house collection is non-empty, and {@link SliderCatalog#toMap} drops a group that received no sliders.
 * A hub of companies therefore serves NO household sliders and a hub of houses serves NO company sliders —
 * issue #155's "regarding the houses sliders, only show them when there are houses included in your ehub
 * configuration" is the existing gate seeing a shorter list, not a new branch.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public interface SliderScope {

    /** Loader slider-GC identities of the MAIN interface (Loader.initializeSpecificSliderGC). */
    String MAIN_SOLAR_SLIDER = "Main solarfarm slider";
    String MAIN_WIND_SLIDER = "Main windfarm slider";
    String MAIN_BATTERY_SLIDER = "Main battery slider";

    /**
     * Loader slider-GC identities of the ENERGY-HUB dashboard — the source's
     * {@code p_defaultEnergyHubSliderGCName_solarfarm/_windfarm/_battery}, which
     * {@code UI_EnergyHub.f_addSliderEAGridConnections} looks up by exactly these names.
     *
     * <p>They have existed in lux2 since the loader was ported
     * ({@code energy.lux.loader.SliderGCBuilder}, which creates all three whenever the project has more than
     * one company building) and nothing has ever read them until now.
     */
    String EHUB_SOLAR_SLIDER = "EnergyHub solarfarm slider";
    String EHUB_WIND_SLIDER = "EnergyHub windfarm slider";
    String EHUB_BATTERY_SLIDER = "EnergyHub battery slider";

    /** {@code f_getActiveSliderGridConnections_houses} — every ACTIVE house in the scope. */
    List<GCHouse> activeHouses(EnergyModel em);

    /** {@code f_getActiveSliderGridConnections_utilities} — every ACTIVE company in the scope. */
    List<GCUtility> activeUtilities(EnergyModel em);

    /**
     * {@code f_getAllSliderGridConnections_houses} — every house in the scope, active or paused.
     *
     * <p>The distinction is the source's own: the percentage sliders read the ACTIVE population (you cannot
     * convert a connection that is switched off), while the presence gates and the demand sliders run over
     * all of them ({@code f_setDemandIncrease} is given the whole collection).
     */
    List<GCHouse> allHouses(EnergyModel em);

    /** {@code f_getAllSliderGridConnections_utilities} — every company in the scope, active or paused. */
    List<GCUtility> allUtilities(EnergyModel em);

    /** {@code f_getAllSliderGridConnections_chargers} — the public chargers in the scope. */
    List<GCPublicCharger> chargers(EnergyModel em);

    /** {@code f_getAllSliderGridConnections_production} — the production sites in the scope. */
    List<GCEnergyProduction> production(EnergyModel em);

    /** {@code f_getAllSliderGridConnections_gridBatteries} — the grid batteries in the scope. */
    List<GCGridBattery> gridBatteries(EnergyModel em);

    /** Which solar slider-GC the collective "Zon op land" slider drives for this scope. */
    String solarSliderId();

    /** Which wind slider-GC the collective "Wind op land" slider drives for this scope. */
    String windSliderId();

    /** Which battery slider-GC the collective "Buurtbatterij capaciteit" slider drives for this scope. */
    String batterySliderId();

    /** A stable key for caching one built catalog per scope. */
    String cacheKey();

    // ------------------------------------------------------------------ the two implementations

    /** The MAIN interface: the whole model, bound to the three {@code Main * slider} GCs. */
    static SliderScope wholeModel() {
        return WholeModel.INSTANCE;
    }

    /**
     * The ENERGY-HUB dashboard: the hub's member connections, bound to the three {@code EnergyHub * slider}
     * GCs. Ids that no connection in the model carries are simply absent from every list — a stale member id
     * narrows the scope instead of throwing, which is what a hub whose model was reloaded under it should do.
     */
    static Members members(Collection<String> memberIds) {
        return new Members(memberIds);
    }

    /** The whole model — every list is the model's own collection, so this is today's behaviour verbatim. */
    final class WholeModel implements SliderScope {
        private static final WholeModel INSTANCE = new WholeModel();

        private WholeModel() {}

        @Override public List<GCHouse> activeHouses(EnergyModel em) {
            List<GCHouse> out = new ArrayList<>();
            for (GCHouse h : em.Houses) if (h.v_isActive) out.add(h);
            return out;
        }

        @Override public List<GCUtility> activeUtilities(EnergyModel em) {
            List<GCUtility> out = new ArrayList<>();
            for (GCUtility gc : em.UtilityConnections) if (gc.v_isActive) out.add(gc);
            return out;
        }

        @Override public List<GCHouse> allHouses(EnergyModel em) { return new ArrayList<>(em.Houses); }

        @Override public List<GCUtility> allUtilities(EnergyModel em) { return new ArrayList<>(em.UtilityConnections); }

        @Override public List<GCPublicCharger> chargers(EnergyModel em) { return new ArrayList<>(em.PublicChargers); }

        @Override public List<GCEnergyProduction> production(EnergyModel em) { return new ArrayList<>(em.EnergyProductionSites); }

        @Override public List<GCGridBattery> gridBatteries(EnergyModel em) { return new ArrayList<>(em.GridBatteries); }

        @Override public String solarSliderId() { return MAIN_SOLAR_SLIDER; }
        @Override public String windSliderId() { return MAIN_WIND_SLIDER; }
        @Override public String batterySliderId() { return MAIN_BATTERY_SLIDER; }
        @Override public String cacheKey() { return "model"; }
    }

    /** One energy hub: the members, by class. */
    final class Members implements SliderScope {
        private final Set<String> ids;
        private final String key;

        private Members(Collection<String> memberIds) {
            // Sorted + deduplicated, so two requests naming the same hub in a different order are ONE cache
            // entry and not two catalogs with two independently-mutated ordered-asset lists.
            TreeSet<String> sorted = new TreeSet<>();
            for (String id : memberIds) if (id != null && !id.isBlank()) sorted.add(id);
            this.ids = Collections.unmodifiableSet(sorted);
            this.key = "ids:" + String.join(",", sorted);
        }

        /** The member ids, sorted — what the server echoes back so the caller can see what it addressed. */
        public Set<String> ids() { return ids; }

        private boolean has(GridConnection gc) { return ids.contains(gc.p_gridConnectionID); }

        @Override public List<GCHouse> activeHouses(EnergyModel em) {
            List<GCHouse> out = new ArrayList<>();
            for (GCHouse h : em.Houses) if (h.v_isActive && has(h)) out.add(h);
            return out;
        }

        @Override public List<GCUtility> activeUtilities(EnergyModel em) {
            List<GCUtility> out = new ArrayList<>();
            for (GCUtility gc : em.UtilityConnections) if (gc.v_isActive && has(gc)) out.add(gc);
            return out;
        }

        @Override public List<GCHouse> allHouses(EnergyModel em) {
            List<GCHouse> out = new ArrayList<>();
            for (GCHouse h : em.Houses) if (has(h)) out.add(h);
            return out;
        }

        @Override public List<GCUtility> allUtilities(EnergyModel em) {
            List<GCUtility> out = new ArrayList<>();
            for (GCUtility gc : em.UtilityConnections) if (has(gc)) out.add(gc);
            return out;
        }

        @Override public List<GCPublicCharger> chargers(EnergyModel em) {
            List<GCPublicCharger> out = new ArrayList<>();
            for (GCPublicCharger gc : em.PublicChargers) if (has(gc)) out.add(gc);
            return out;
        }

        /**
         * The hub's production sites: its members PLUS its own collective slider-GC, which is what
         * {@code f_addSliderEAGridConnections} adds to the hub coop before the tabs are built. Without it the
         * "Zon op land" reading would count the slider's own park as outside the hub and report it as
         * already-installed background instead of as the slider's own doing.
         */
        @Override public List<GCEnergyProduction> production(EnergyModel em) {
            List<GCEnergyProduction> out = new ArrayList<>();
            for (GCEnergyProduction gc : em.EnergyProductionSites) {
                if (has(gc) || EHUB_SOLAR_SLIDER.equals(gc.p_gridConnectionID) || EHUB_WIND_SLIDER.equals(gc.p_gridConnectionID)) {
                    out.add(gc);
                }
            }
            return out;
        }

        @Override public List<GCGridBattery> gridBatteries(EnergyModel em) {
            List<GCGridBattery> out = new ArrayList<>();
            for (GCGridBattery gc : em.GridBatteries) {
                if (has(gc) || EHUB_BATTERY_SLIDER.equals(gc.p_gridConnectionID)) out.add(gc);
            }
            return out;
        }

        @Override public String solarSliderId() { return EHUB_SOLAR_SLIDER; }
        @Override public String windSliderId() { return EHUB_WIND_SLIDER; }
        @Override public String batterySliderId() { return EHUB_BATTERY_SLIDER; }
        @Override public String cacheKey() { return key; }
    }
}
