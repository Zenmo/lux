package energy.lux.uiservices.inputs.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_VehicleType;
import java.util.List;
import java.util.function.Predicate;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class RegionMobilitySavingsSlider {
    private static final Predicate<I_Vehicle> IS_CAR = vehicle -> vehicle.getVehicleType() == OL_VehicleType.CAR;
    private static final Predicate<I_Vehicle> IS_COMPANY_VEHICLE = vehicle -> vehicle.getVehicleType() == OL_VehicleType.VAN || vehicle.getVehicleType() == OL_VehicleType.TRUCK;

    public static double householdMobilitySavings_pct(List<GCNeighborhood> neighborhoods) {
        return mobilitySavings_pct(neighborhoods, IS_CAR);
    }

    public static double companyMobilitySavings_pct(List<GCNeighborhood> neighborhoods) {
        return mobilitySavings_pct(neighborhoods, IS_COMPANY_VEHICLE);
    }

    public static void setHouseholdMobilitySavings_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood GC_NBH : neighborhoods) {
            List<I_Vehicle> all_Cars = findAll(GC_NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE || vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE);
            all_Cars.forEach(car -> car.getTripTracker().setDistanceScaling_fr(1 - sliderValue_pct / 100.0));
        }
    }

    public static void setCompanyMobilitySavings_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood GC_NBH : neighborhoods) {
            List<I_Vehicle> all_CompanyVehicles = findAll(GC_NBH.c_vehicleAssets, IS_COMPANY_VEHICLE::test);
            all_CompanyVehicles.forEach(vehicle -> vehicle.getTripTracker().setDistanceScaling_fr(1 - sliderValue_pct / 100.0));
        }
    }

    private static double mobilitySavings_pct(List<GCNeighborhood> neighborhoods, Predicate<I_Vehicle> vehicleFilter) {
        double totalDistanceScaling_fr = 0;
        int nbGCsWithVehicles = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            I_Vehicle vehicle = findFirst(NBH.c_vehicleAssets, vehicleFilter::test);
            if (vehicle != null) {
                totalDistanceScaling_fr += vehicle.getTripTracker().getDistanceScaling_fr();
                nbGCsWithVehicles++;
            }
        }
        return nbGCsWithVehicles > 0 ? (1 - totalDistanceScaling_fr / nbGCsWithVehicles) * 100.0 : 0;
    }
}
