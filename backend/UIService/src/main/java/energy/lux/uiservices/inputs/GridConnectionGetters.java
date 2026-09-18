package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import java.util.ArrayList;
import java.util.List;

public final class GridConnectionGetters {
    //Slider grid connection IDs
    public static final String MAIN_SOLAR_SLIDER_GC_ID = "Main solarfarm slider";
    public static final String MAIN_WIND_SLIDER_GC_ID = "Main windfarm slider";
    public static final String MAIN_BATTERY_SLIDER_GC_ID = "Main battery slider";

    private GridConnectionGetters() {
    }

    //Grid connections
    public static List<GridConnection> getActiveGridConnections(EnergyModel em) {
        return new ArrayList<>(em.f_getActiveGridConnections());
    }

    public static List<GridConnection> getPausedGridConnections(EnergyModel em) {
        return new ArrayList<>(em.f_getPausedGridConnections());
    }

    public static List<GridConnection> getAllGridConnections(EnergyModel em) {
        return new ArrayList<>(em.f_getAllGridConnections());
    }

    //Houses
    public static List<GCHouse> getActiveHouses(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCHouse.class);
    }

    public static List<GCHouse> getPausedHouses(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCHouse.class);
    }

    public static List<GCHouse> getAllHouses(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCHouse.class);
    }

    //Companies
    public static List<GCUtility> getActiveCompanies(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCUtility.class);
    }

    public static List<GCUtility> getPausedCompanies(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCUtility.class);
    }

    public static List<GCUtility> getAllCompanies(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCUtility.class);
    }

    //Public chargers
    public static List<GCPublicCharger> getActivePublicChargers(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCPublicCharger.class);
    }

    public static List<GCPublicCharger> getPausedPublicChargers(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCPublicCharger.class);
    }

    public static List<GCPublicCharger> getAllPublicChargers(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCPublicCharger.class);
    }

    //Grid batteries
    public static List<GCGridBattery> getActiveGridBatteries(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCGridBattery.class);
    }

    public static List<GCGridBattery> getPausedGridBatteries(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCGridBattery.class);
    }

    public static List<GCGridBattery> getAllGridBatteries(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCGridBattery.class);
    }

    //Energy production sites
    public static List<GCEnergyProduction> getActiveEnergyProductionSites(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> getPausedEnergyProductionSites(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCEnergyProduction.class);
    }

    public static List<GCEnergyProduction> getAllEnergyProductionSites(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCEnergyProduction.class);
    }

    //Energy conversion sites
    public static List<GCEnergyConversion> getActiveEnergyConversionSites(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCEnergyConversion.class);
    }

    public static List<GCEnergyConversion> getPausedEnergyConversionSites(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCEnergyConversion.class);
    }

    public static List<GCEnergyConversion> getAllEnergyConversionSites(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCEnergyConversion.class);
    }

    //District heating systems
    public static List<GCDistrictHeating> getActiveDistrictHeatingSystems(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCDistrictHeating.class);
    }

    public static List<GCDistrictHeating> getPausedDistrictHeatingSystems(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCDistrictHeating.class);
    }

    public static List<GCDistrictHeating> getAllDistrictHeatingSystems(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCDistrictHeating.class);
    }

    //Neighborhoods
    public static List<GCNeighborhood> getActiveNeighborhoods(EnergyModel em) {
        return ofType(em.f_getActiveGridConnections(), GCNeighborhood.class);
    }

    public static List<GCNeighborhood> getPausedNeighborhoods(EnergyModel em) {
        return ofType(em.f_getPausedGridConnections(), GCNeighborhood.class);
    }

    public static List<GCNeighborhood> getAllNeighborhoods(EnergyModel em) {
        return ofType(em.f_getAllGridConnections(), GCNeighborhood.class);
    }

    //Slider grid connections
    public static GCEnergyProduction getSolarFarmSliderGC(EnergyModel em) {
        return byId(getAllEnergyProductionSites(em), MAIN_SOLAR_SLIDER_GC_ID);
    }

    public static GCEnergyProduction getWindFarmSliderGC(EnergyModel em) {
        return byId(getAllEnergyProductionSites(em), MAIN_WIND_SLIDER_GC_ID);
    }

    public static GCGridBattery getBatterySliderGC(EnergyModel em) {
        return byId(getAllGridBatteries(em), MAIN_BATTERY_SLIDER_GC_ID);
    }

    public static List<GCEnergyProduction> getSolarAndWindFarmSliderGCs(EnergyModel em) {
        List<GCEnergyProduction> productionSliderGCs = new ArrayList<>();
        GCEnergyProduction solar = getSolarFarmSliderGC(em);
        GCEnergyProduction wind = getWindFarmSliderGC(em);
        if (solar != null) {
            productionSliderGCs.add(solar);
        }
        if (wind != null) {
            productionSliderGCs.add(wind);
        }
        return productionSliderGCs;
    }

    private static <T extends GridConnection> List<T> ofType(List<GridConnection> gridConnections, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (GridConnection gc : gridConnections) {
            if (type.isInstance(gc)) {
                out.add(type.cast(gc));
            }
        }
        return out;
    }

    private static <T extends GridConnection> T byId(List<T> gridConnections, String gridConnectionID) {
        for (T gc : gridConnections) {
            if (gridConnectionID.equals(gc.p_gridConnectionID)) {
                return gc;
            }
        }
        return null;
    }
}
