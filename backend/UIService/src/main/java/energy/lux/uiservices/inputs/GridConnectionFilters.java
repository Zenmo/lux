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
    public static List<GridConnection> active(List<GridConnection> gridConnections) {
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
    public static List<GridConnection> paused(List<GridConnection> gridConnections) {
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
    public static List<GCHouse> houses(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCHouse.class);
    }

    /** {@code f_getActiveSliderGridConnections_houses}. */
    public static List<GCHouse> activeHouses(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCHouse.class);
    }

    public static List<GCHouse> pausedHouses(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCHouse.class);
    }

    /** Every company in this set, active and paused alike. */
    public static List<GCUtility> companies(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCUtility.class);
    }

    /** {@code f_getActiveSliderGridConnections_utilities}. */
    public static List<GCUtility> activeCompanies(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCUtility.class);
    }

    public static List<GCUtility> pausedCompanies(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCUtility.class);
    }

    /**
     * The whole charger pool in this set. The public-charger slider both counts and MOVES paused ones —
     * 0 % shows none, 100 % shows all twenty — so this one is rarely wanted narrowed to the active ones.
     */
    public static List<GCPublicCharger> publicChargers(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCPublicCharger.class);
    }

    public static List<GCPublicCharger> activePublicChargers(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCPublicCharger.class);
    }

    public static List<GCPublicCharger> pausedPublicChargers(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCPublicCharger.class);
    }

    /**
     * {@code f_getAllSliderGridConnections_production} — what the collective solar and wind sliders count
     * as ALREADY STANDING before they add anything.
     */
    public static List<GCEnergyProduction> energyProductionSites(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> activeEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> pausedEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCEnergyProduction.class);
    }

    /** {@code f_getAllSliderGridConnections_gridBatteries}, the same role for the battery slider. */
    public static List<GCGridBattery> gridBatteries(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCGridBattery.class);
    }

    public static List<GCGridBattery> activeGridBatteries(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCGridBattery.class);
    }

    public static List<GCGridBattery> pausedGridBatteries(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCGridBattery.class);
    }

    public static List<GCEnergyConversion> energyConversionSites(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCEnergyConversion.class);
    }

    public static List<GCEnergyConversion> activeEnergyConversionSites(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCEnergyConversion.class);
    }

    public static List<GCEnergyConversion> pausedEnergyConversionSites(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCEnergyConversion.class);
    }

    public static List<GCDistrictHeating> districtHeatingSystems(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCDistrictHeating.class);
    }

    public static List<GCDistrictHeating> activeDistrictHeatingSystems(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCDistrictHeating.class);
    }

    public static List<GCDistrictHeating> pausedDistrictHeatingSystems(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCDistrictHeating.class);
    }

    public static List<GCNeighborhood> neighborhoods(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCNeighborhood.class);
    }

    public static List<GCNeighborhood> activeNeighborhoods(List<GridConnection> gridConnections) {
        return ofType(active(gridConnections), GCNeighborhood.class);
    }

    public static List<GCNeighborhood> pausedNeighborhoods(List<GridConnection> gridConnections) {
        return ofType(paused(gridConnections), GCNeighborhood.class);
    }

    // ------------------------------------------------------------------ the collective slider connections
    /**
     * The connection this set's "Zon op land" builds on.
     *
     * <p>These three are the only filters that are not a plain narrowing, because "Zon op land", "Wind op
     * land" and "Buurtbatterij capaciteit" do not spread over a collection — each sets the capacity of ONE
     * synthetic connection, and the loader makes a set for the main screen and a set for the energy hub.
     *
     * <p><b>The main screen's connection wins, then the hub's.</b> The area is handed every connection the
     * model holds and so carries both sets; a hub is handed its own coop and carries only its own. Naming
     * them in that order is what tells the two screens apart, and it means no list has to be in any
     * particular order for the answer to be right.
     *
     * <p>Falling back a third time to ANY connection flagged {@code p_isSliderGC} is not decoration: the
     * loader skips {@code Main solarfarm slider} when the dataset supplies a slider solarfarm of its own,
     * under its own id, and only makes the {@code EnergyHub *} set for a dataset with more than one company
     * building. Such a project has a perfectly good slider connection under neither name.
     *
     * @throws IllegalStateException when the set carries no slider connection of this kind at all
     */
    public static GCEnergyProduction sliderSolarFarm(List<GridConnection> gridConnections) {
        return sliderProduction(gridConnections, OL_EnergyAssetType.PHOTOVOLTAIC,
                MAIN_SOLAR_SLIDER_GC_ID, EHUB_SOLAR_SLIDER_GC_ID, "solar");
    }

    /** As {@link #sliderSolarFarm}, for "Wind op land". */
    public static GCEnergyProduction sliderWindFarm(List<GridConnection> gridConnections) {
        return sliderProduction(gridConnections, OL_EnergyAssetType.WINDMILL,
                MAIN_WIND_SLIDER_GC_ID, EHUB_WIND_SLIDER_GC_ID, "wind");
    }

    /** As {@link #sliderSolarFarm}, for "Buurtbatterij capaciteit". */
    public static GCGridBattery sliderBattery(List<GridConnection> gridConnections) {
        List<GCGridBattery> batteries = gridBatteries(gridConnections);
        GCGridBattery gc = findFirst(batteries, b -> MAIN_BATTERY_SLIDER_GC_ID.equals(b.p_gridConnectionID));
        if (gc == null) {
            gc = findFirst(batteries, b -> EHUB_BATTERY_SLIDER_GC_ID.equals(b.p_gridConnectionID));
        }
        if (gc == null) {
            gc = findFirst(batteries, b -> b.p_isSliderGC && b.p_batteryAsset != null);
        }
        if (gc == null) {
            throw new IllegalStateException("no battery slider connection among these grid connections - "
                    + "expected " + MAIN_BATTERY_SLIDER_GC_ID + ", " + EHUB_BATTERY_SLIDER_GC_ID
                    + " or a connection flagged p_isSliderGC");
        }
        return gc;
    }

    /**
     * Solar and wind together, the pair the collective curtailment checkbox toggles.
     */
    public static List<GCEnergyProduction> sliderSolarAndWindFarms(List<GridConnection> gridConnections) {
        return List.of(sliderSolarFarm(gridConnections), sliderWindFarm(gridConnections));
    }

    // ------------------------------------------------------------------ by id
    /** One connection of this set by its id, or {@code null}. */
    public static GridConnection byId(List<GridConnection> gridConnections, String gridConnectionID) {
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
     * The slider production site of this kind: the main screen's by name, else the hub's by name, else any
     * connection flagged {@code p_isSliderGC} that carries the right asset.
     *
     * <p>The ASSET is what tells a solar slider connection from a wind one in that last step — both are
     * {@code p_isSliderGC} {@code GCEnergyProduction} and the loader gives each exactly one 0-capacity
     * production asset. Read off {@code c_productionAssets} rather than off
     * {@code v_liveAssetsMetaData.activeAssetFlows}, because these connections sit PAUSED at 0 capacity
     * until their slider is moved and live asset flows are exactly what a paused connection has none of —
     * it is also how {@code SolarFieldSlider.setSolarField_ha} finds the asset to set.
     */
    private static GCEnergyProduction sliderProduction(
            List<GridConnection> gridConnections,
            OL_EnergyAssetType assetType,
            String mainId,
            String energyHubId,
            String what
    ) {
        List<GCEnergyProduction> sites = energyProductionSites(gridConnections);
        GCEnergyProduction gc = findFirst(sites, p -> mainId.equals(p.p_gridConnectionID));
        if (gc == null) {
            gc = findFirst(sites, p -> energyHubId.equals(p.p_gridConnectionID));
        }
        if (gc == null) {
            gc = findFirst(sites, p -> p.p_isSliderGC && carries(p, assetType));
        }
        if (gc == null) {
            throw new IllegalStateException("no " + what + " slider connection among these grid connections"
                    + " - expected " + mainId + ", " + energyHubId
                    + " or a connection flagged p_isSliderGC");
        }
        return gc;
    }

    private static boolean carries(GCEnergyProduction gc, OL_EnergyAssetType assetType) {
        for (J_EAProduction asset : gc.c_productionAssets) {
            if (asset.getEAType() == assetType) {
                return true;
            }
        }
        return false;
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
