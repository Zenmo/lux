package energy.lux.uiservices.inputs.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.Arrays;
import java.util.List;
import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static java.lang.Math.max;

public class RegionPersonalCarsSlider {
    public static final int ELECTRIC_SLIDER_INDEX = 0;
    public static final int FOSSIL_FUEL_SLIDER_INDEX = 1;

    public static double electricCars_pct(List<GCNeighborhood> neighborhoods) {
        return carShare_pct(neighborhoods, OL_EnergyAssetType.ELECTRIC_VEHICLE);
    }

    public static double fossilFuelCars_pct(List<GCNeighborhood> neighborhoods) {
        return carShare_pct(neighborhoods, OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE);
    }

    public static void setVehiclesPersonalCars(EnergyModel em, int sliderIndex, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        double pct_electric = sliderIndex == ELECTRIC_SLIDER_INDEX ? sliderValue_pct : electricCars_pct(neighborhoods);
        double pct_fossilFuel = sliderIndex == FOSSIL_FUEL_SLIDER_INDEX ? sliderValue_pct : fossilFuelCars_pct(neighborhoods);

        double[] pctArray = {pct_electric, pct_fossilFuel};
        double pctExcess = Arrays.stream(pctArray).sum() - 100;
        for (int i = 0; i < pctArray.length; i++) {
            if (i != sliderIndex) {
                pctArray[i] = max(0, pctArray[i] - pctExcess);
                pctExcess = Arrays.stream(pctArray).sum() - 100;
            }
        }
        if (pctExcess != 0) {
            traceln("Sliders don't add up to 100%!");
        }

        for (GCNeighborhood GC_NBH : neighborhoods) {
            List<I_Vehicle> all_EVCars = findAll(GC_NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE);
            List<I_Vehicle> all_DieselCars = findAll(GC_NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE);

            double totalNbCars = 0;
            for (I_Vehicle car : all_EVCars) {
                totalNbCars += car.getVehicleScaling_fr();
            }
            for (I_Vehicle car : all_DieselCars) {
                totalNbCars += car.getVehicleScaling_fr();
            }
            final double finalTotalNbCars = totalNbCars;

            all_EVCars.forEach(car -> car.setVehicleScaling((finalTotalNbCars * pctArray[ELECTRIC_SLIDER_INDEX] / 100.0) / all_EVCars.size()));
            all_DieselCars.forEach(car -> car.setVehicleScaling((finalTotalNbCars * pctArray[FOSSIL_FUEL_SLIDER_INDEX] / 100.0) / all_DieselCars.size()));
        }
    }

    private static double carShare_pct(List<GCNeighborhood> neighborhoods, OL_EnergyAssetType carType) {
        double nbCarsOfType = 0;
        double totalNbOfCars = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            for (I_Vehicle vehicle : NBH.c_vehicleAssets) {
                if (vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE || vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE) {
                    totalNbOfCars += vehicle.getVehicleScaling_fr();
                    if (vehicle.getEAType() == carType) {
                        nbCarsOfType += vehicle.getVehicleScaling_fr();
                    }
                }
            }
        }
        return nbCarsOfType / totalNbOfCars * 100.0;
    }
}
