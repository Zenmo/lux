package energy.lux.uiservices.inputs;

import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public final class GridConnectionFilters {
    public static final String MAIN_SOLAR_SLIDER_GC_ID = "Main solarfarm slider";
    public static final String MAIN_WIND_SLIDER_GC_ID = "Main windfarm slider";
    public static final String MAIN_BATTERY_SLIDER_GC_ID = "Main battery slider";
    public static final String EHUB_SOLAR_SLIDER_GC_ID = "EnergyHub solarfarm slider";
    public static final String EHUB_WIND_SLIDER_GC_ID = "EnergyHub windfarm slider";
    public static final String EHUB_BATTERY_SLIDER_GC_ID = "EnergyHub battery slider";

    private GridConnectionFilters() {
    }

    public static List<GridConnection> getActive(List<GridConnection> gridConnections) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : gridConnections) {
            if (gc.f_isActive()) {
                out.add(gc);
            }
        }
        return out;
    }

    public static List<GridConnection> getPaused(List<GridConnection> gridConnections) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : gridConnections) {
            if (!gc.f_isActive()) {
                out.add(gc);
            }
        }
        return out;
    }

    public static List<GCHouse> getHouses(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCHouse.class);
    }

    public static List<GCHouse> getActiveHouses(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCHouse.class);
    }

    public static List<GCHouse> getPausedHouses(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCHouse.class);
    }

    public static List<GCUtility> getCompanies(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCUtility.class);
    }

    public static List<GCUtility> getActiveCompanies(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCUtility.class);
    }

    public static List<GCUtility> getPausedCompanies(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCUtility.class);
    }

    public static List<GCPublicCharger> getPublicChargers(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCPublicCharger.class);
    }

    public static List<GCPublicCharger> getActivePublicChargers(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCPublicCharger.class);
    }

    public static List<GCPublicCharger> getPausedPublicChargers(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCPublicCharger.class);
    }

    public static List<GCEnergyProduction> getEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(gridConnections, GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> getActiveEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(getActive(gridConnections), GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> getPausedEnergyProductionSites(List<GridConnection> gridConnections) {
        return ofType(getPaused(gridConnections), GCEnergyProduction.class);
    }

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

    public static GCEnergyProduction getSliderSolarFarm(List<GridConnection> gridConnections) {
        return sliderProduction(gridConnections, OL_EnergyAssetType.PHOTOVOLTAIC, MAIN_SOLAR_SLIDER_GC_ID, EHUB_SOLAR_SLIDER_GC_ID);
    }

    public static GCEnergyProduction getSliderWindFarm(List<GridConnection> gridConnections) {
        return sliderProduction(gridConnections, OL_EnergyAssetType.WINDMILL, MAIN_WIND_SLIDER_GC_ID, EHUB_WIND_SLIDER_GC_ID);
    }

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

    public static List<GCEnergyProduction> getSliderSolarAndWindFarms(List<GridConnection> gridConnections) {
        return List.of(getSliderSolarFarm(gridConnections), getSliderWindFarm(gridConnections));
    }

    /** A company dashboard control acts on exactly one connection: the one whose screen is open. */
    public static GridConnection getSingle(List<GridConnection> gridConnections) {
        if (gridConnections.size() != 1) {
            throw new IllegalArgumentException(
                    "a company control acts on exactly one grid connection, not " + gridConnections.size()
            );
        }
        return gridConnections.get(0);
    }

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
