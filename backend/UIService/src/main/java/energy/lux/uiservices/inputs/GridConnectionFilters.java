package energy.lux.uiservices.inputs;

import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.ArrayList;
import java.util.List;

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
 * Where the connections come from is {@link GridConnectionScopes}' business, and it is the only place
 * that names any of them.
 *
 * <p><b>Every result is a fresh list.</b> The inputs are, or are derived from, the model's own
 * collections ({@code c_gridConnections}, {@code c_pausedGridConnections}); handing one of those back
 * would let a caller sort or add and change the model by accident. A copy costs nothing at these sizes
 * and the sliders do hold on to what they are given.
 */
public final class GridConnectionFilters {

    private GridConnectionFilters() {
    }

    // ------------------------------------------------------------------ by state
    /**
     * The connections the engine is currently simulating.
     *
     * <p>{@code f_isActive()} rather than a membership test on {@code c_gridConnections}: pausing a
     * connection moves it between the model's two collections AND sets the flag, so the flag answers for
     * a list that has already left the model's hands. {@code GridConnectionScopesTest} pins the two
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
     * The connection this set's "Zon op land" builds on, or {@code null} when it carries none.
     *
     * <p>These three are the only filters that are not a plain narrowing, because "Zon op land", "Wind op
     * land" and "Buurtbatterij capaciteit" do not spread over a collection — each sets the capacity of ONE
     * synthetic 0-capacity connection the loader prepends ({@code energy.lux.loader.SliderGCBuilder}), and
     * the loader makes a set for the main screen and a set for the energy hub.
     *
     * <p><b>So they take the FIRST slider connection of their kind in the list, and that is a contract on
     * the list.</b> {@link GridConnectionScopes} puts a scope's own collective connections in front of
     * everything else, so the area's list answers with {@code Main solarfarm slider} and a hub's with its
     * own — even though the area's list also CONTAINS the hub's, which is what keeps a farm the hub built
     * inside the area's standing total. Order matters nowhere else: the effects intersect the list with
     * {@code EnergyModel.orderedCollections}, which is where asset ordering lives.
     */
    public static GCEnergyProduction sliderSolarFarm(List<GridConnection> gridConnections) {
        return firstSliderProduction(gridConnections, OL_EnergyAssetType.PHOTOVOLTAIC);
    }

    /** As {@link #sliderSolarFarm}, for "Wind op land". */
    public static GCEnergyProduction sliderWindFarm(List<GridConnection> gridConnections) {
        return firstSliderProduction(gridConnections, OL_EnergyAssetType.WINDMILL);
    }

    /** As {@link #sliderSolarFarm}, for "Buurtbatterij capaciteit". */
    public static GCGridBattery sliderBattery(List<GridConnection> gridConnections) {
        for (GCGridBattery gc : gridBatteries(gridConnections)) {
            if (gc.p_isSliderGC) {
                return gc;
            }
        }
        return null;
    }

    /**
     * Solar and wind together, the pair the collective curtailment checkbox toggles. Never holds a null.
     */
    public static List<GCEnergyProduction> sliderSolarAndWindFarms(List<GridConnection> gridConnections) {
        List<GCEnergyProduction> out = new ArrayList<>();
        GCEnergyProduction solar = sliderSolarFarm(gridConnections);
        GCEnergyProduction wind = sliderWindFarm(gridConnections);
        if (solar != null) {
            out.add(solar);
        }
        if (wind != null) {
            out.add(wind);
        }
        return out;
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
     * The first slider production site carrying an asset of this type.
     *
     * <p>The ASSET is what tells a solar slider connection from a wind one — both are {@code p_isSliderGC}
     * {@code GCEnergyProduction} and the loader gives each exactly one 0-capacity production asset
     * ({@code SliderGCBuilder}). Read off {@code c_productionAssets} rather than off
     * {@code v_liveAssetsMetaData.activeAssetFlows}, because these connections sit PAUSED at 0 capacity
     * until their slider is moved and live asset flows are exactly what a paused connection has none of —
     * it is also how {@code SolarFieldSlider.setSolarField_ha} finds the asset to set.
     */
    private static GCEnergyProduction firstSliderProduction(
            List<GridConnection> gridConnections,
            OL_EnergyAssetType assetType
    ) {
        for (GCEnergyProduction gc : energyProductionSites(gridConnections)) {
            if (!gc.p_isSliderGC) {
                continue;
            }
            for (J_EAProduction asset : gc.c_productionAssets) {
                if (asset.getEAType() == assetType) {
                    return gc;
                }
            }
        }
        return null;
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
