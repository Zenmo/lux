package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.temporary.LoaderRandom;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static java.lang.Math.abs;

public class RegionWindfarmSlider {
    public static final String WINDTURBINE_NAME = "Windmill onshore";
    public static final double SMALL_SCALE_WIND_POWER_KW = 5;
    public static final double MEDIUM_SCALE_WIND_POWER_KW = 500;
    public static final double LARGE_SCALE_WIND_POWER_KW = 3600;

    public static double nbWindturbines(double ratedPower_kW, List<GCNeighborhood> neighborhoods) {
        int nbWindturbines = 0;
        double totalWindPowerOfUnknownSize_kW = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            for (J_EAProduction windTurbine : NBH.c_productionAssets) {
                if (windTurbine.getEAType() != OL_EnergyAssetType.WINDMILL) {
                    continue;
                }
                double capacity_kW = windTurbine.getCapacityElectric_kW();
                if (capacity_kW == ratedPower_kW) {
                    nbWindturbines++;
                }
                else if (capacity_kW != SMALL_SCALE_WIND_POWER_KW && capacity_kW != MEDIUM_SCALE_WIND_POWER_KW && capacity_kW != LARGE_SCALE_WIND_POWER_KW) {
                    totalWindPowerOfUnknownSize_kW += capacity_kW;
                }
            }
        }
        if (ratedPower_kW == LARGE_SCALE_WIND_POWER_KW) {
            nbWindturbines += roundToInt(totalWindPowerOfUnknownSize_kW / LARGE_SCALE_WIND_POWER_KW);
        }
        return nbWindturbines;
    }

    public static void setWindturbines(EnergyModel em, double numberOfTurbines, double ratedPower_kW, List<GCNeighborhood> neighborhoods, LoaderRandom rng) {
        int numberOfTurbinesRequired = roundToInt(numberOfTurbines - nbWindturbines(ratedPower_kW, neighborhoods));

        if (numberOfTurbinesRequired > 0) {
            List<GCNeighborhood> neighborhoodsWithGIS = neighborhoods.stream().filter(NBH -> NBH.c_connectedGISObjects.size() > 0).toList();
            if (neighborhoodsWithGIS.isEmpty()) {
                throw new IllegalStateException("No neighborhood with a GIS object to place a wind turbine in.");
            }
            for (int turbinesBuilt = 0; turbinesBuilt < numberOfTurbinesRequired; turbinesBuilt++) {
                GCNeighborhood GC_NBH = neighborhoodsWithGIS.get(rng.uniformDiscr(0, neighborhoodsWithGIS.size() - 1));
                new J_EAProduction(GC_NBH, OL_EnergyAssetType.WINDMILL, WINDTURBINE_NAME, OL_EnergyCarriers.ELECTRICITY, ratedPower_kW, em.p_timeParameters, em.pp_windProduction_fr);
            }
        }
        else if (numberOfTurbinesRequired < 0) {
            List<J_EAProduction> removableTurbines = removableWindturbines(ratedPower_kW, neighborhoods);
            for (int turbinesRemoved = 0; turbinesRemoved < abs(numberOfTurbinesRequired) && !removableTurbines.isEmpty(); turbinesRemoved++) {
                J_EAProduction turbine = removableTurbines.remove(rng.uniformDiscr(0, removableTurbines.size() - 1));
                turbine.removeEnergyAsset();
            }
        }
    }

    private static List<J_EAProduction> removableWindturbines(double ratedPower_kW, List<GCNeighborhood> neighborhoods) {
        List<J_EAProduction> turbines = new ArrayList<>();
        for (GCNeighborhood NBH : neighborhoods) {
            for (J_EAProduction EA : NBH.c_productionAssets) {
                if (EA.getEAType() == OL_EnergyAssetType.WINDMILL && EA.getCapacityElectric_kW() == ratedPower_kW && !NBH.existingWindfarms.contains(EA)) {
                    turbines.add(EA);
                }
            }
        }
        return turbines;
    }
}
