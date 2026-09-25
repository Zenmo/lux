package energy.lux.uiservices.inputs.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import java.util.Arrays;
import java.util.List;
import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static java.lang.Math.max;

public class RegionCompanyVehiclesSlider {
    public static final int ELECTRIC_SLIDER_INDEX = 0;
    public static final int HYDROGEN_SLIDER_INDEX = 1;
    public static final int FOSSIL_FUEL_SLIDER_INDEX = 2;

    public static double companyVehicles_pct(OL_EnergyCarriers fuelType, List<GCNeighborhood> neighborhoods) {
        double nbCompanyVehiclesOfFuelType = 0;
        double totalNbOfCompanyVehicles = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            for (I_Vehicle vehicle : NBH.c_vehicleAssets) {
                if (vehicle.getVehicleType() == OL_VehicleType.VAN || vehicle.getVehicleType() == OL_VehicleType.TRUCK) {
                    totalNbOfCompanyVehicles += vehicle.getVehicleScaling_fr();
                    if (vehicle.getFuelType() == fuelType) {
                        nbCompanyVehiclesOfFuelType += vehicle.getVehicleScaling_fr();
                    }
                }
            }
        }
        return nbCompanyVehiclesOfFuelType / totalNbOfCompanyVehicles * 100.0;
    }

    public static void setVehiclesCompanies(EnergyModel em, int sliderIndex, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        double pct_electric = sliderIndex == ELECTRIC_SLIDER_INDEX ? sliderValue_pct : companyVehicles_pct(OL_EnergyCarriers.ELECTRICITY, neighborhoods);
        double pct_hydrogen = sliderIndex == HYDROGEN_SLIDER_INDEX ? sliderValue_pct : companyVehicles_pct(OL_EnergyCarriers.HYDROGEN, neighborhoods);
        double pct_fossilFuel = sliderIndex == FOSSIL_FUEL_SLIDER_INDEX ? sliderValue_pct : companyVehicles_pct(OL_EnergyCarriers.PETROLEUM_FUEL, neighborhoods);

        double[] pctArray = {pct_electric, pct_hydrogen, pct_fossilFuel};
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
            setVehicleScalings(GC_NBH, OL_EnergyAssetType.ELECTRIC_VAN, OL_EnergyAssetType.HYDROGEN_VAN, OL_EnergyAssetType.PETROLEUM_FUEL_VAN, pctArray);
            setVehicleScalings(GC_NBH, OL_EnergyAssetType.ELECTRIC_TRUCK, OL_EnergyAssetType.HYDROGEN_TRUCK, OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK, pctArray);
        }
    }

    private static void setVehicleScalings(GCNeighborhood GC_NBH, OL_EnergyAssetType electricType, OL_EnergyAssetType hydrogenType, OL_EnergyAssetType fossilFuelType, double[] pctArray) {
        List<I_Vehicle> all_EVs = findAll(GC_NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == electricType);
        List<I_Vehicle> all_Hydrogen = findAll(GC_NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == hydrogenType);
        List<I_Vehicle> all_Diesel = findAll(GC_NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == fossilFuelType);

        double totalNbVehicles = 0;
        for (I_Vehicle vehicle : all_EVs) totalNbVehicles += vehicle.getVehicleScaling_fr();
        for (I_Vehicle vehicle : all_Hydrogen) totalNbVehicles += vehicle.getVehicleScaling_fr();
        for (I_Vehicle vehicle : all_Diesel) totalNbVehicles += vehicle.getVehicleScaling_fr();
        final double finalTotalNbVehicles = totalNbVehicles;

        all_EVs.forEach(vehicle -> vehicle.setVehicleScaling((finalTotalNbVehicles * pctArray[ELECTRIC_SLIDER_INDEX] / 100.0) / all_EVs.size()));
        all_Hydrogen.forEach(vehicle -> vehicle.setVehicleScaling((finalTotalNbVehicles * pctArray[HYDROGEN_SLIDER_INDEX] / 100.0) / all_Hydrogen.size()));
        all_Diesel.forEach(vehicle -> vehicle.setVehicleScaling((finalTotalNbVehicles * pctArray[FOSSIL_FUEL_SLIDER_INDEX] / 100.0) / all_Diesel.size()));
    }
}
