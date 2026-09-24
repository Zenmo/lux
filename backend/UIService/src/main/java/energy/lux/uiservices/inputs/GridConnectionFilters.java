package energy.lux.uiservices.inputs;

import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

/**
 * Narrowing a set of grid connections: by state (active / paused), by type (houses, companies, public
 * chargers, …) and by the role one of them plays for a collective slider.
 *
 * <p>These are the source's {@code f_getActiveSliderGridConnections_houses} and friends — with the
 * emphasis where the source puts it. {@code UI_Tabs} is handed a COLLECTION of grid connections and every
 * tab then asks that collection for the ones it is about; the main screen is handed the model's, and
 * {@code UI_EnergyHub} hands its own tabs the hub's coop ({@code f_initializeEnergyHubTabs}). So the
 * question a tab asks is never "which houses does this model have" but "which of THESE are houses", and
 * that is the only question this class answers.
 *
 * <p><b>No {@link energy.lux.engine.EnergyModel} anywhere in here, on purpose.</b> A filter that could
 * reach the model could quietly widen its own input, which is exactly the bug a narrower screen invites.
 * Which connections a screen is about comes from {@link InputCatalog#getGCIds} and
 * {@link InputCatalog#getGCIdsOfCoop}.
 *
 * <p><b>Every result is a fresh list.</b> The inputs are, or are derived from, the model's own
 * collections ({@code c_gridConnections}, {@code c_pausedGridConnections}); handing one of those back
 * would let a caller sort or add and change the model by accident. A copy costs nothing at these sizes
 * and the sliders do hold on to what they are given.
 */
public final class GridConnectionFilters {

    /**
     * The six 0-capacity connections the loader prepends ({@code energy.lux.loader.SliderGCBuilder}):
     * one set for the main screen, one for the energy hub. They are the only grid connections this
     * codebase knows by name, and this is the only place that names them.
     */
    public static final String MAIN_SOLAR_SLIDER_GC_ID = "Main solarfarm slider";
    public static final String MAIN_WIND_SLIDER_GC_ID = "Main windfarm slider";
    public static final String MAIN_BATTERY_SLIDER_GC_ID = "Main battery slider";
    public static final String EHUB_SOLAR_SLIDER_GC_ID = "EnergyHub solarfarm slider";
    public static final String EHUB_WIND_SLIDER_GC_ID = "EnergyHub windfarm slider";
    public static final String EHUB_BATTERY_SLIDER_GC_ID = "EnergyHub battery slider";

    private GridConnectionFilters() {
    }

    // ------------------------------------------------------------------ by state
    /**
     * The connections the engine is currently simulating.
     *
     * <p>{@code f_isActive()} rather than a membership test on {@code c_gridConnections}: pausing a
     * connection moves it between the model's two collections AND sets the flag, so the flag answers for
     * a list that has already left the model's hands. {@code GridConnectionFiltersTest} pins the two
     * against each other.
     */
    public static List<GridConnection> getActive(List<GridConnection> gridConnections) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : gridConnections) {
            if (gc.f_isActive()) {
                out.add(gc);
            }
        }
        return out;
    }

    /**
     * The connections that are switched off — a charger pool the slider has not reached yet, or a
     * collective slider's synthetic connection before anything is built on it.
     */
    public static List<GridConnection> getPaused(List<GridConnection> gridConnections) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : gridConnections) {
            if (!gc.f_isActive()) {
                out.add(gc);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ by type
    /** Every house in this set, active and paused alike. */
    public static List<GCHouse> getHouses(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCHouse.class);
    }

    /** {@code f_getActiveSliderGridConnections_houses}. */
    public static List<GCHouse> getActiveHouses(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCHouse.class);
    }

    public static List<GCHouse> getPausedHouses(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCHouse.class);
    }

    /** Every company in this set, active and paused alike. */
    public static List<GCUtility> getCompanies(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCUtility.class);
    }

    /** {@code f_getActiveSliderGridConnections_utilities}. */
    public static List<GCUtility> getActiveCompanies(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCUtility.class);
    }

    public static List<GCUtility> getPausedCompanies(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCUtility.class);
    }

    /**
     * The whole charger pool in this set. The public-charger slider both counts and MOVES paused ones —
     * 0 % shows none, 100 % shows all twenty — so this one is rarely wanted narrowed to the active ones.
     */
    public static List<GCPublicCharger> getPublicChargers(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCPublicCharger.class);
    }

    public static List<GCPublicCharger> getActivePublicChargers(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCPublicCharger.class);
    }

    public static List<GCPublicCharger> getPausedPublicChargers(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCPublicCharger.class);
    }

    /**
     * {@code f_getAllSliderGridConnections_production} — what the collective solar and wind sliders count
     * as ALREADY STANDING before they add anything.
     */
    public static List<GCEnergyProduction> getEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> getActiveEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> getPausedEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCEnergyProduction.class);
    }

    /** {@code f_getAllSliderGridConnections_gridBatteries}, the same role for the battery slider. */
    public static List<GCGridBattery> getGridBatteries(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCGridBattery.class);
    }

    public static List<GCGridBattery> getActiveGridBatteries(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCGridBattery.class);
    }

    public static List<GCGridBattery> getPausedGridBatteries(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCGridBattery.class);
    }

    public static List<GCEnergyConversion> getEnergyConversionSites(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCEnergyConversion.class);
    }

    public static List<GCEnergyConversion> getActiveEnergyConversionSites(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCEnergyConversion.class);
    }

    public static List<GCEnergyConversion> getPausedEnergyConversionSites(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCEnergyConversion.class);
    }

    public static List<GCDistrictHeating> getDistrictHeatingSystems(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCDistrictHeating.class);
    }

    public static List<GCDistrictHeating> getActiveDistrictHeatingSystems(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCDistrictHeating.class);
    }

    public static List<GCDistrictHeating> getPausedDistrictHeatingSystems(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCDistrictHeating.class);
    }

    public static List<GCNeighborhood> getNeighborhoods(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCNeighborhood.class);
    }

    public static List<GCNeighborhood> getActiveNeighborhoods(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCNeighborhood.class);
    }

    public static List<GCNeighborhood> getPausedNeighborhoods(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCNeighborhood.class);
    }

    // ------------------------------------------------------------------ the collective slider connections
    /**
     * The connection this set's "Zon op land" builds on.
     *
     * <p>The three collective sliders are the only ones that are not a plain narrowing: each sets the
     * capacity of ONE synthetic connection rather than spreading over a collection, and the loader makes a
     * set for the main screen and a set for the energy hub.
     *
     * <p><b>The main connection by name, then the hub's.</b> The area is handed every connection the model
     * holds and so carries both sets, and takes the main one; a hub is handed its own coop, which carries
     * only its own. That is what tells the two screens apart, and it means no list has to be in any
     * particular order for the answer to be right.
     *
     * <p>Named, not selected on a flag. The source's {@code f_getMainInterfaceSliderEAGCs} still picks by
     * {@code p_isSliderGC} and uses these names only to EXCLUDE the hub's, but that flag is being taken out
     * of the loader and the engine, so nothing here depends on it. A dataset that supplies its own slider
     * connection under some third id therefore throws, and the message says which ids were expected.
     *
     * @throws IllegalStateException when the set carries no slider connection of this kind at all
     */
    public static GCEnergyProduction getSliderSolarFarm(List<GridConnection> gridConnections) {
        return sliderProduction(gridConnections, OL_EnergyAssetType.PHOTOVOLTAIC, MAIN_SOLAR_SLIDER_GC_ID, EHUB_SOLAR_SLIDER_GC_ID);
    }

    /** As {@link #getSliderSolarFarm}, for "Wind op land". */
    public static GCEnergyProduction getSliderWindFarm(List<GridConnection> gridConnections) {
        return sliderProduction(gridConnections, OL_EnergyAssetType.WINDMILL, MAIN_WIND_SLIDER_GC_ID, EHUB_WIND_SLIDER_GC_ID);
    }

    /** As {@link #getSliderSolarFarm}, for "Buurtbatterij capaciteit". */
    public static GCGridBattery getSliderBattery(List<GridConnection> gridConnections) {
        List<GCGridBattery> batteries = getGridBatteries(gridConnections);
        GCGridBattery gc = findFirst(batteries, b -> MAIN_BATTERY_SLIDER_GC_ID.equals(b.p_gridConnectionID));
        if (gc == null) {
            gc = findFirst(batteries, b -> EHUB_BATTERY_SLIDER_GC_ID.equals(b.p_gridConnectionID));
        }
        if (gc == null) {
            throw new IllegalStateException("no battery slider connection among these grid connections - "
                    + "expected " + MAIN_BATTERY_SLIDER_GC_ID + ", " + EHUB_BATTERY_SLIDER_GC_ID);
        }
        return gc;
    }

    /**
     * Solar and wind together, the pair the collective curtailment checkbox toggles.
     */
    public static List<GCEnergyProduction> getSliderSolarAndWindFarms(List<GridConnection> gridConnections) {
        return List.of(getSliderSolarFarm(gridConnections), getSliderWindFarm(gridConnections));
    }

    // ------------------------------------------------------------------ by id
    /** One connection of this set by its id, or {@code null}. */
    public static GridConnection getById(List<GridConnection> gridConnections, String gridConnectionID) {
        if (gridConnectionID == null) {
            return null;
        }
        for (GridConnection gc : gridConnections) {
            if (gridConnectionID.equals(gc.p_gridConnectionID)) {
                return gc;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers
    /**
     * The slider production site of this kind: the main screen's by name, else the hub's.
     *
     * <p>{@code assetType} no longer selects anything — the two ids already say which farm is wanted — but
     * it names the kind in the failure message, so "no PHOTOVOLTAIC slider connection" tells you which of
     * the two collective rows could not be served.
     */
    private static GCEnergyProduction sliderProduction(
            List<GridConnection> gridConnections,
            OL_EnergyAssetType assetType,
            String mainId,
            String energyHubId
    ) {
        List<GCEnergyProduction> sites = getEnergyProductionSites(gridConnections);
        GCEnergyProduction gc = findFirst(sites, p -> mainId.equals(p.p_gridConnectionID));
        if (gc == null) {
            gc = findFirst(sites, p -> energyHubId.equals(p.p_gridConnectionID));
        }
        if (gc == null) {
            throw new IllegalStateException("no " + assetType + " slider connection among these grid"
                    + " connections - expected " + mainId + ", " + energyHubId);
        }
        return gc;
    }

    private static <T extends GridConnection> List<T> ofType(
            List<? extends GridConnection> gridConnections,
            Class<T> type
    ) {
        List<T> out = new ArrayList<>();
        for (GridConnection gc : gridConnections) {
            if (type.isInstance(gc)) {
                out.add(type.cast(gc));
            }
        }
        return out;
    }
}
